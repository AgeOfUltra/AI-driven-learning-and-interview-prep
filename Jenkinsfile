pipeline {
    agent any

    parameters {
        string(name: 'REGISTRY', defaultValue: 'docker.io', description: 'Registry host[:port], without https:// (docker.io, ghcr.io, myhost:5000)')
        string(name: 'ENV_CREDENTIAL_ID', defaultValue: 'prepnotes-env', description: 'ID of the Jenkins "Secret file" credential that holds your .env')
        string(name: 'IMAGE_NAME', defaultValue: 'youruser/prepnotes', description: 'Image path in the registry, e.g. youruser/prepnotes (own registry: prepnotes)')
        string(name: 'VERSION', defaultValue: '', description: 'Image tag such as v01. Leave empty for an automatic tag')
    }

    options {
        disableConcurrentBuilds()
        timestamps()
        timeout(time: 45, unit: 'MINUTES')
    }

    environment {
        DOCKER_BUILDKIT = '1'
        DOCKER_CONFIG = "${WORKSPACE}/.docker-ci"   // keeps the registry login inside this job
    }

    stages {
        stage('Clean Up') {
            steps {
                deleteDir()
            }
        }
        stage('Build') {
            steps {
                script {
                    def auto = "${env.BUILD_NUMBER}-${env.GIT_COMMIT.take(7)}"
                    env.TAG = params.VERSION?.trim() ?: auto
                    if (!(env.TAG ==~ /[A-Za-z0-9_][A-Za-z0-9_.-]{0,127}/)) {
                        error "Invalid image tag: ${env.TAG}"
                    }
                    env.IMAGE = "${params.REGISTRY}/${params.IMAGE_NAME}"
                    env.CI_ID = "prepnotes-ci-${auto}"
                }
                // builds the React app and the jar (tests run in the next stage)
                sh 'docker build --target backend -t "$CI_ID" .'
            }
        }

        stage('Test') {
            steps {
                sh '''
                    rm -rf test-results
                    docker network create "$CI_ID"
                    docker run -d --name "$CI_ID-db" --network "$CI_ID" --network-alias db \
                        -e POSTGRES_DB=prepnotes -e POSTGRES_USER=ci -e POSTGRES_PASSWORD=ci \
                        pgvector/pgvector:pg16

                    for i in $(seq 1 30); do
                        docker exec "$CI_ID-db" pg_isready -h 127.0.0.1 -U ci -d prepnotes && break
                        sleep 2
                    done
                    # stop here with a clear error if the database never became ready
                    docker exec "$CI_ID-db" pg_isready -h 127.0.0.1 -U ci -d prepnotes

                    # throwaway values, used only by the tests.
                    # Tests must use this database (SPRING_DATASOURCE_*); there is no Docker socket
                    # in this container, so Testcontainers cannot start anything here.
                    docker run --name "$CI_ID-test" --network "$CI_ID" \
                        -e SPRING_DATASOURCE_URL=jdbc:postgresql://db:5432/prepnotes \
                        -e SPRING_DATASOURCE_USERNAME=ci \
                        -e SPRING_DATASOURCE_PASSWORD=ci \
                        -e APP_JWT_SECRET="$(head -c 32 /dev/urandom | base64)" \
                        -e GOOGLE_CLIENT_ID=ci-dummy \
                        -e GOOGLE_CLIENT_SECRET=ci-dummy \
                        -e ANTHROPIC_API_KEY=ci-dummy \
                        -e DJL_CACHE_DIR=/root/.cache/djl \
                        -v prepnotes-ci-cache:/root/.cache \
                        -v prepnotes-ci-gradle:/root/.gradle \
                        "$CI_ID" ./gradlew test --no-daemon -x buildFrontend
                '''
            }
            post {
                always {
                    sh 'docker cp "$CI_ID-test:/app/build/test-results" test-results || true'
                    junit allowEmptyResults: true, testResults: 'test-results/**/*.xml'
                }
            }
        }

        stage('Package') {
            steps {
                sh 'docker build -t "$IMAGE:$TAG" -t "$IMAGE:latest" .'
            }
        }

        stage('Push') {
            // only the main branch publishes images, so feature branches cannot overwrite "latest"
            when { expression { (env.GIT_BRANCH ?: '').endsWith('/master') || env.GIT_BRANCH == 'master' } }
            steps {
                withCredentials([usernamePassword(credentialsId: 'docker-registry',
                                                  usernameVariable: 'REG_USER',
                                                  passwordVariable: 'REG_PASS')]) {
                    sh '''
                        echo "$REG_PASS" | docker login "$REGISTRY" -u "$REG_USER" --password-stdin
                        docker push "$IMAGE:$TAG"
                        docker push "$IMAGE:latest"
                    '''
                }
            }
        }

        stage('Deploy') {
            // same branch rule as Push: only main goes live
            when { expression { (env.GIT_BRANCH ?: '').endsWith('/master') || env.GIT_BRANCH == 'master' } }
            steps {
                withCredentials([
                    file(credentialsId: params.ENV_CREDENTIAL_ID, variable: 'ENV_FILE'),
                    usernamePassword(credentialsId: 'docker-registry',
                                     usernameVariable: 'REG_USER',
                                     passwordVariable: 'REG_PASS')
                ]) {
                    // never print $ENV_FILE or run "docker compose config" here: both would show the secrets
                    sh '''
                        echo "$REG_PASS" | docker login "$REGISTRY" -u "$REG_USER" --password-stdin
                        export APP_IMAGE="$IMAGE:$TAG"

                        # --env-file fills the ${VARS} inside docker-compose.yml; ENV_FILE feeds env_file: for the app
                        docker compose -p ai-driven --env-file "$ENV_FILE" pull app
                        docker compose -p ai-driven --env-file "$ENV_FILE" up -d --no-build
                        docker compose -p ai-driven --env-file "$ENV_FILE" logs --tail 80 app

                        # wait until the app reports healthy (the first start downloads the embedding model)
                        for i in $(seq 1 40); do
                            status=$(docker inspect -f '{{.State.Health.Status}}' prepnotes-app 2>/dev/null || echo starting)
                            [ "$status" = "healthy" ] && exit 0
                            sleep 5
                        done
                        docker compose --env-file "$ENV_FILE" logs --tail 80 app
                        exit 1
                    '''
                }
            }
        }
    }

    post {
        always {
            sh '''
                docker rm -f -v "$CI_ID-test" "$CI_ID-db" || true
                docker network rm "$CI_ID" || true
                docker rmi "$CI_ID" "$IMAGE:$TAG" "$IMAGE:latest" || true
                rm -rf "$DOCKER_CONFIG"
            '''
        }
    }
}