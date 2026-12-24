# AI Engineering Copilot

An AI platform for engineering teams. The first module, a knowledge assistant, is built and working. A pull request reviewer and natural-language analytics are planned next.

**Status:** in progress (started Nov 2026). Knowledge assistant done, runs with Docker Compose, CI green. Deployment to AWS is next.

## Problem

Engineering teams lose time in three ways:

- Knowledge is scattered across docs and wikis, so the same questions get asked again and again.
- Pull requests wait for reviews, and reviewers miss issues.
- Nobody can easily see how code reviews and questions are going without writing SQL or building dashboards.

## Solution

One web platform with three modules:

1. **Knowledge assistant (built):** upload documents, ask questions in plain English, and get streamed answers with page citations. If the documents don't support an answer, it says so instead of guessing.
2. **PR reviewer (planned):** when a pull request opens on GitHub, review the changes against the team's standards and post comments.
3. **Analytics (planned):** ask questions about the platform's own data (review findings, usage, AI cost) and get charts back, using safe read-only queries.

## What the knowledge assistant does

- Sign up and log in with JWT authentication. Every user only sees and searches their own documents.
- Upload PDFs. A background worker splits them into chunks and creates embeddings (768 numbers per chunk that capture its meaning).
- Ask a question. The app finds the closest chunks, sends them with the question to Gemini, and streams the answer back piece by piece (SSE), with page numbers.
- Answers are shown as formatted markdown.

## Architecture

```mermaid
flowchart LR
    B["Browser (React + TypeScript)"] -->|"port 3000"| N["nginx: serves the React build and forwards /api/"]
    N -->|"/api/"| S["Spring Boot backend"]
    S --> P[("Postgres + pgvector")]
    S --> R[("Redis: answer cache and rate limits")]
    S --> G["Gemini API: embeddings and answers"]
```

### Upload path

```mermaid
sequenceDiagram
    participant U as User
    participant S as Spring Boot
    participant G as Gemini
    participant P as Postgres + pgvector
    U->>S: Upload PDF (JWT)
    S->>S: Save file, split into chunks (background worker)
    S->>G: Embed each chunk
    G-->>S: 768 numbers per chunk
    S->>P: Store chunk text + embedding
```

### Ask path

```mermaid
sequenceDiagram
    participant U as User
    participant S as Spring Boot
    participant R as Redis
    participant G as Gemini
    participant P as Postgres + pgvector
    U->>S: Question (JWT)
    S->>S: Check token, get owner id
    S->>R: Same question asked before?
    R-->>S: Cache hit: return saved answer and stop
    S->>G: Embed the question
    S->>P: Closest chunks for this owner (top 5)
    S->>S: Keep chunks with distance <= 0.45
    Note over S: Nothing close enough: "not found", Gemini is not called
    S->>S: Check daily spend limit
    S->>G: Question + chunks, ask for an answer
    G-->>U: Answer streams back piece by piece
    S->>R: Save answer in cache
```

## Tech stack

| Part | Technology |
|---|---|
| Frontend | React, TypeScript, Vite |
| Web server | nginx (serves the build, forwards `/api/` to the backend) |
| Backend | Java 17, Spring Boot 4.2, Spring Security (JWT) |
| Database | PostgreSQL 18 with pgvector |
| Cache and counters | Redis 7 |
| AI | Gemini (embeddings and answers) |
| Packaging | Docker, Docker Compose (multi-stage builds) |
| CI | GitHub Actions |

## Roadmap

- [x] Repository and Spring Boot skeleton
- [x] Database, user login (JWT)
- [x] React login page
- [x] Document upload, list, delete
- [x] Knowledge assistant: text extraction, chunking, RAG, streaming, citations, evals
- [x] Docker image for every part, full Docker Compose, CI on every push
- [x] First deployment on AWS
- [ ] PR reviewer
- [ ] Analytics module
- [ ] Decision log, demo video

## Run it with Docker

You need Docker Desktop and a Gemini API key.

1. Clone the repo and open the project folder.
2. Create a `.env` file in the project root with three values:
   ```
   DB_PASSWORD=<choose a database password>
   JWT_SECRET=<a long random string, at least 32 characters>
   GEMINI_API_KEY=<your Gemini API key>
   ```
   `.env` is ignored by Git. Never commit real values.
3. Start everything:
   ```
   docker compose up --build -d
   ```
4. Open http://localhost:3000, create an account, upload a PDF, and ask a question.

Only nginx is open to the outside (port 3000). The backend has no published port. Postgres and Redis data live in Docker volumes, so `docker compose down` keeps your data. `docker compose down -v` deletes it.

## Run locally for development

Prerequisites: Java 17, Node.js (LTS), PostgreSQL 18 with the pgvector extension, Redis, and a Gemini API key.

1. **Database:** create a database named `copilot` and run `CREATE EXTENSION IF NOT EXISTS vector;` in it.
2. **Redis:** start it on port 6379 (for example `docker compose up -d redis`).
3. **Environment variables** (never commit these): `DB_PASSWORD`, `JWT_SECRET`, `GEMINI_API_KEY`.
4. **Backend** (from the `backend` folder):
   ```
   .\mvnw spring-boot:run
   ```
   Health check: http://localhost:8080/api/health
5. **Frontend** (from the `frontend` folder, in a second terminal):
   ```
   npm install
   npm run dev
   ```
   Open http://localhost:5173. The dev server forwards `/api` calls to the backend on port 8080.

## Design decisions

**Distance cutoff, chosen with an eval.** The search keeps only chunks within a distance of 0.45 (lower means closer). I wrote 36 test questions (30 answerable, 6 that the documents cannot answer) and ran them at different cutoffs:

| Cutoff | Total correct | Answerable | Unanswerable rejected |
|---|---|---|---|
| 0.30 | 21 / 36 | 16 / 30 | 5 / 6 |
| 0.35 | 31 / 36 | 27 / 30 | 4 / 6 |
| 0.40 | 33 / 36 | 30 / 30 | 3 / 6 |
| 0.45 | 32 / 36 | 30 / 30 | 2 / 6 |
| 0.50 | 30 / 36 | 30 / 30 | 0 / 6 |

0.40 scored one point higher, but its hardest answerable question was only just inside the cutoff, so the margin was too thin. I kept 0.45. Unanswerable questions that are close in topic cannot be rejected by distance, so the answer prompt must refuse them.

**Redis for counters and cache.** The login rate limit (5 attempts per minute per client) and the answer cache live in Redis: it is in memory, counts atomically, and expires keys by itself. Cache entries last about an hour, with a small random offset so they don't all expire together. Clearing a user's cache uses `SCAN`, not `KEYS`, so Redis is never blocked.

**Cost control.** Token usage is recorded for every answer, and a daily spend limit per user stops runaway cost.

**Streaming and resilience.** Answers stream over SSE. Gemini "busy" errors are retried and shown as a friendly message, and unexpected errors are logged with the owner id (never the question text).

**Real client IP behind nginx.** nginx passes `X-Forwarded-For`, and the backend trusts it only from the proxy, so the login rate limit counts per user, not per nginx.

**Tests and CI.** GitHub Actions runs the backend tests (with Postgres and Redis containers) and builds the frontend on every push. Tests that call the real Gemini API are skipped in CI and run locally. The retrieval eval runs only on request.

## Deployed on AWS

The app runs as a demo on an AWS EC2 server (t3.small, Ubuntu) in Mumbai.
Docker Compose runs four containers: frontend (nginx), backend (Spring Boot), PostgreSQL with pgvector, and Redis.

**Network**
- Only nginx on port 80 is open to users.
- SSH (port 22) is open only to my own IP.
- Postgres and Redis have no published ports. The backend reaches them over Docker's private network.

**Run on the server**
docker compose -f docker-compose.prod.yml up -d --build

`docker-compose.prod.yml` uses `restart: unless-stopped`, so containers come back after a crash or a reboot. The normal `docker-compose.yml` is for local development.

**Backup**
./scripts/backup.sh
This saves a dated SQL dump of the database to `~/backups`. A backup on the same server only protects against mistakes, so I would copy it to S3 or another machine.

**Not production yet**
No HTTPS or domain, no monitoring or alerts, open signup, and the public IP changes when the instance is stopped and started. The instance is stopped when I'm not demoing.
