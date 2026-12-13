// Needs: Docker on the agent, and two credentials: "docker-registry" (username/password) and "gcp-deploy-key" (secret file).
pipeline {
    agent any

    parameters {
        string(name: 'REGISTRY', defaultValue: 'docker.io', description: 'Registry host[:port], without https://')
        string(name: 'IMAGE_NAME', defaultValue: 'marveltony/prepnotes', description: 'Image path in the registry')
        string(name: 'VERSION', defaultValue: '', description: 'Image tag such as v02. Leave empty for an automatic tag')
    }

    // checks GitHub every few minutes and builds only when there is a new commit
    triggers { pollSCM('H/2 * * * *') }

    options {
        disableConcurrentBuilds()
        timestamps()
        timeout(time: 45, unit: 'MINUTES')
    }

    environment {
        DOCKER_BUILDKIT = '1'
        DOCKER_CONFIG = "${WORKSPACE}/.docker-ci"   // keeps the registry login inside this job
        GCP_PROJECT = 'intense-guru-517507-q5'
        GCP_ZONE = 'asia-south1-a'
    }

    stages {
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

                    # throwaway values, used only by the tests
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
            when { expression { (env.GIT_BRANCH ?: '').endsWith('master') } }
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
            when { expression { (env.GIT_BRANCH ?: '').endsWith('master') } }
            steps {
                withCredentials([file(credentialsId: 'gcp-deploy-key', variable: 'GCP_KEY')]) {
                    // the key goes in through stdin, so nothing has to be mounted from the Jenkins container
                    sh '''
                        REF=$(docker inspect --format '{{index .RepoDigests 0}}' "$IMAGE:$TAG")

                        docker run --rm -i -e REF="$REF" -e PROJECT="$GCP_PROJECT" -e ZONE="$GCP_ZONE" \
                            google/cloud-sdk:slim bash -c '
                                set -e
                                cat > /tmp/key.json
                                gcloud auth activate-service-account --key-file=/tmp/key.json --quiet
                                gcloud compute ssh prepnotes-vm --project "$PROJECT" --zone "$ZONE" \
                                    --tunnel-through-iap --ssh-key-expire-after=10m --quiet --command "
                                    sudo k3s kubectl set image deployment/prepnotes app=$REF &&
                                    { sudo k3s kubectl rollout status deployment/prepnotes --timeout=6m ||
                                      { sudo k3s kubectl rollout undo deployment/prepnotes; exit 1; }; }"
                            ' < "$GCP_KEY"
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