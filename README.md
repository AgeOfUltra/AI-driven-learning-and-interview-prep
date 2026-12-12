# PrepNotes

PrepNotes is a study-notes app for uploading Markdown topics, reading them, and asking questions grounded in those notes. Chat can optionally include web results from Tavily. Admins can also provide note search, web search, and topic-listing tools to external MCP clients.

## Features

- Email/password and Google sign-in with `VIEWER` and `ADMIN` roles.
- Markdown topic uploads, section-based reading, and admin topic management.
- Semantic note search using local embeddings and PostgreSQL with `pgvector`.
- Chat answers with note sources and optional web search.
- Streamable HTTP MCP server at `/mcp` for admin clients.
- React frontend bundled with Spring Boot, or served separately by Vite during development.

## How it works

1. An admin uploads a UTF-8 `.md` or `.markdown` file. PrepNotes parses its metadata and splits the content into sections at H1–H3 headings.
2. The topic and sections are saved in PostgreSQL. Sections are divided into chunks of up to about 900 characters, embedded locally, and stored in `pgvector`.
3. For each question, the backend retrieves relevant note chunks and optionally searches Tavily. It sends this context and the question to the configured LLM endpoint and streams answer and source events to the frontend.

The chat panel calls the backend research service directly; it does not use MCP. MCP is a separate interface for external clients.

## Technology and requirements

- Backend: Java 17, Spring Boot, Spring Security, Spring Data JPA, Spring AI
- Frontend: React 18, Vite, React Router
- Database: PostgreSQL 16 with `pgvector`
- Embeddings: local Transformers model, 384 dimensions
- Chat model: Cloudflare Worker endpoint, configurable with `LLM_URL`
- Optional web search: Tavily

You need Java 17 or newer, Docker Compose (or PostgreSQL with `pgvector`), Google OAuth client credentials, and an LLM API key. Internet access is needed on first build/run to download Gradle, frontend packages, and the local embedding model. Gradle downloads Node.js 20.18.0 for frontend builds, so a separate Node installation is not needed for Gradle tasks.

## Local setup

### Configure environment

Create a `.env` file in the project root. It is ignored by Git; do not commit real credentials.

```dotenv
DB_NAME=prepnotes
SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/prepnotes
SPRING_DATASOURCE_USERNAME=prepnotes
SPRING_DATASOURCE_PASSWORD=prepnotes

# Generate with: openssl rand -base64 32
APP_JWT_SECRET=replace-with-a-base64-secret-of-at-least-32-bytes

GOOGLE_CLIENT_ID=your-google-client-id
GOOGLE_CLIENT_SECRET=your-google-client-secret
LLM_API_KEY=your-llm-worker-api-key

# Optional settings
# LLM_URL=https://assistant.marveltony007.workers.dev/chat
# TAVILY_API_KEY=your-tavily-api-key
# APP_JWT_TTL_MINUTES=60
# APP_FRONTEND_URL=http://localhost:5173
# APP_COOKIE_SECURE=false
```

The datasource settings, Google OAuth credentials, and `APP_JWT_SECRET` must be set for the backend to start. The JWT secret must be valid Base64 encoding of at least 32 bytes. `LLM_API_KEY` is required for chat; `LLM_URL` defaults to the Worker URL shown above. `TAVILY_API_KEY` is optional: without it, chat can still use notes but web search is unavailable.

For Google sign-in, register `http://localhost:8080/login/oauth2/code/google` as an authorized redirect URI for the OAuth client.

### Start the database and backend

```bash
docker compose up -d db
./gradlew bootRun
```

The Compose file starts `pgvector/pgvector:pg16` on `127.0.0.1:5432`, using database settings from `.env`. The backend runs at `http://localhost:8080`; Flyway applies migrations on startup. Gradle builds the frontend and includes it in the Spring Boot application.

Build the application or run its tests with:

```bash
./gradlew build
./gradlew test
```

### Optional Vite development server

Keep the backend running, then in a second terminal:

```bash
cd frontend
npm install
npm run dev
```

Open `http://localhost:5173`. Vite proxies `/api` and `/oauth2` to `http://localhost:8080`.

## Create an admin account

Email/password signups are `VIEWER` accounts. After signing up, promote your account in PostgreSQL:

```sql
UPDATE users SET role = 'ADMIN' WHERE email = 'you@example.com';
```

For the Compose database, connect with `docker compose exec db psql -U prepnotes -d prepnotes`. Log out and back in after promotion so the new JWT has the updated role.

## Upload notes

Upload `.md` or `.markdown` files from the admin page. Files must be valid UTF-8 and are limited to 1 MB. Optional front matter supports `title`, `slug`, `tags`, and `difficulty`:

```markdown
---
title: Docker Basics
slug: docker-basics
tags:
  - containers
  - devops
difficulty: beginner
---

# Images

An image is a template used to create containers.

## Building an image

Use `docker build` to create an image from a Dockerfile.
```

The title defaults to the first H1 heading or, if absent, the filename. A slug is generated from the title unless supplied. Re-uploading a topic with the same slug replaces it. Indexing happens after saving the topic; if it fails, the upload remains and an admin can re-index that topic or all topics from the admin page.

## Authentication and access

Sign-in sets an `HttpOnly`, `SameSite=Lax` cookie named `access_token`. Its lifetime defaults to 60 minutes and is configurable with `APP_JWT_TTL_MINUTES`.

| Role | Access |
| --- | --- |
| `VIEWER` | Read topics and use chat |
| `ADMIN` | Viewer access, plus upload/delete/re-index topics and use `/mcp` |

For HTTPS deployments, set `APP_COOKIE_SECURE=true` so the authentication cookie is only sent over HTTPS.

## API overview

| Method | Path | Access | Purpose |
| --- | --- | --- | --- |
| `POST` | `/api/auth/signup` | Public | Create a viewer account |
| `POST` | `/api/auth/login` | Public | Sign in and set the auth cookie |
| `POST` | `/api/auth/logout` | Public | Clear the auth cookie |
| `GET` | `/api/auth/me` | Signed in | Get the current account |
| `GET` | `/api/topics` | Signed in | List topics |
| `GET` | `/api/topics/{slug}` | Signed in | Read a topic |
| `POST` | `/api/chat` | Signed in | Ask a question; returns server-sent events (SSE) |
| `GET` | `/api/admin/topics` | Admin | List topics in the admin view |
| `POST` | `/api/admin/topics` | Admin | Upload multipart field `file` |
| `DELETE` | `/api/admin/topics/{slug}` | Admin | Delete a topic and its vectors |
| `POST` | `/api/admin/topics/reindex` | Admin | Re-index all topics |
| `POST` | `/api/admin/topics/{slug}/reindex` | Admin | Re-index one topic |
| Streamable HTTP | `/mcp` | Admin | MCP tools for note search, web search, and listing topics |

Chat is limited to 15 requests per user per minute by default. Set `webSearch` to `false` in a chat request to disable web retrieval for that request. If web search is requested but no Tavily key is configured, chat returns a notice and continues with notes only.

## Connect an MCP client

The server exposes `search_notes`, `web_search`, and `list_topics` to authenticated admins. Configure an MCP client for Streamable HTTP at `http://localhost:8080/mcp` and provide the admin JWT as a bearer token:

```text
Authorization: Bearer <access_token>
```

Use the value of the `access_token` cookie. Treat it as a secret; do not share or commit it.

## Project layout

- `src/main/java/com/ai/assistant/learning/assistant/`: backend application, controllers, security, services, and MCP tools
- `src/main/resources/application.yaml`: application and integration configuration
- `src/main/resources/db/migration/`: Flyway database migrations
- `frontend/src/`: React pages, components, and API client
- `docker-compose.yaml`: local PostgreSQL/`pgvector` service

## Troubleshooting

| Problem | Check |
| --- | --- |
| Backend fails during configuration | Confirm datasource, Google OAuth, and Base64 JWT settings in the root `.env`. |
| Database connection or migration fails | Confirm PostgreSQL is running, credentials match `.env`, and the server has `pgvector`. |
| Chat reports an error | Check `LLM_API_KEY`, `LLM_URL`, network access to the Worker, and backend logs. |
| Web search is unavailable | Set `TAVILY_API_KEY`; chat can still answer using notes without it. |
| Recent uploads are missing from answers | Check the indexing result and run **Re-index all** from the admin page. |
| Vite cannot reach the API | Start the backend on port `8080`; the Vite proxy forwards API and OAuth requests there. |
| Flyway checksum mismatch | Do not edit migrations that have run; create a new migration for schema changes. |