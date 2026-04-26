# Hermes Agent Board

A management & efficiency dashboard for [Hermes Agent](https://hermes-agent.nousresearch.com/).
The board is the operations + review + sedimentation layer that lives next to a Hermes
install, turning long-running agent activity into something you can actually manage.

```
┌──────────────────┐    ┌──────────────────┐    ┌────────────────────┐
│ Browser (Vue 3)  │ ─▶ │ BFF (Spring Boot)│ ─▶ │ Hermes Agent      │
│ /overview        │    │ /api/...         │    │ /api/jobs · /v1/* │
│ /runs · /memory  │ ◀─ │ runs/memory/...  │ ◀─ │ ~/.hermes (sqlite,│
│ /skills · ...    │    │ aggregations     │    │  markdown, skills)│
└──────────────────┘    └──────────────────┘    └────────────────────┘
```

## What it does

| Page | Closes the loop on |
| --- | --- |
| **Overview** | Gateway health, running/blocked counts, success/takeover rate, cost, top error, profile health, live ticker |
| **Board** | Inbox → Running → Blocked → Needs Review → Promote → Done with owner / priority / status edits |
| **Runs** | Paginated runs with model, duration, cost, tool calls; drill into Run Detail |
| **Run Detail** | Real conversation timeline (user / assistant / tool calls), checkpoints, **Promote** button that creates a Hermes cron job from the run's prompt |
| **Review** | Approve / reject items raised by failed runs, memory conflicts and skill candidates |
| **Memory** | Edit / pin / archive memory entries; with `localFsHome` set, edits **write back to `~/.hermes/memories/*.md`** |
| **Skills** | Inventory of every `SKILL.md` with category / version / 30d usage and an enable toggle |
| **Automations** | Create / trigger / pause / resume / delete cron jobs **directly against Hermes `/api/jobs`** |
| **Analytics** | KPI summary, daily volume + success trend, profile compare, failure category breakdown |
| **Nodes / Profiles** | CRUD for connected Hermes installs, per-node connector overrides |
| **Settings** | User & role management |

## Real closed-loop flows

1. **Failure triage** — Overview shows a red profile → click into Run Detail → real timeline shows where it broke → mark / retry / promote.
2. **Capability sedimentation** — successful run on the Promote Candidates list → click *Promote to Cron* → backend reads the original prompt from `state.db`, calls Hermes `POST /api/jobs`, and the new cron appears on the **Automations** page (and on `~/.hermes/cron/jobs.json`).
3. **Memory hygiene** — edit a conflicting memory entry → save → backend writes the updated block back into `~/.hermes/memories/MEMORY.md`. Archive removes the block.
4. **Cron lifecycle** — pause / resume / trigger from the UI go through to Hermes; deleting an automation removes the cron job from Hermes too.

## Repository layout

```
backend/   Spring Boot 3.4 (Java 17), Flyway, JPA, JWT auth, sqlite-jdbc for ~/.hermes/state.db
frontend/  Vue 3 + Element Plus, Pinia, Vue Router, Axios
infra/     Dockerfiles + nginx config for `docker compose --profile app up`
```

## Prerequisites

- JDK 17, Maven 3.9+
- Node 20+, npm 10+
- A running Hermes Agent install (optional but recommended)
- For `local` Spring profile: PostgreSQL 16 (or use the bundled `docker compose up postgres`)

## Quick start (no real Hermes needed)

```bash
# 1. Backend on H2 in-memory db, no external deps
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=demo

# 2. Frontend dev server (proxies /api to localhost:8080)
cd ../frontend
npm install
npm run dev
```

Open http://127.0.0.1:5173 and log in with `admin / admin123`. The demo profile seeds a
disabled `local-hermes` node pointing at `http://127.0.0.1:8642` with `localFsHome` set
to `~/.hermes` — flip it to enabled (or edit the URL/token) and the dashboard will pull
real data on the next sync cycle.

## Connecting to a real Hermes Agent

The board talks to two surfaces of Hermes:

1. **HTTP API server** at `http://127.0.0.1:8642` (configured in `~/.hermes/.env` via
   `API_SERVER_ENABLED=true` / `API_SERVER_KEY=...`). Used for `/health`, cron jobs at
   `/api/jobs`, and rollback. Start it with `hermes gateway run --replace`.
2. **Filesystem at `~/.hermes`** for everything Hermes does not expose over HTTP:
   - `state.db` — runs / sessions / messages
   - `memories/MEMORY.md` + `USER.md` — memory entries
   - `skills/<category>/<name>/SKILL.md` — installed skills

Register a node on the **Nodes** page with:

```
Base URL:        http://127.0.0.1:8642
Access Token:    <value of API_SERVER_KEY>
Connector Type:  HERMES_DASHBOARD
Connector Config:
{
  "localFsHome": "/Users/<you>/.hermes"
}
```

Hit *Sync Profiles* once, then *Sync* (full pipeline), and Runs / Memory / Skills /
Automations populate from your real install.

## Authentication

Seeded users (Flyway `V1__init_auth_tables.sql`):

| Username | Password | Role |
| --- | --- | --- |
| admin    | admin123    | ADMIN    |
| operator | operator123 | OPERATOR |
| reviewer | reviewer123 | REVIEWER |

Access tokens are JWTs (15 min); refresh cookie `hermes_refresh_token` lasts 7 days.
Rotate `JWT_SECRET` and `APP_ENCRYPTION_SECRET` in any non-dev deployment.

## Backend profiles

| Profile | Storage | When to use |
| --- | --- | --- |
| `demo`  | H2 in-memory + Flyway migrations | First-time exploration, CI smoke tests, Playwright e2e |
| `local` | PostgreSQL via docker-compose    | Persistent development; matches production schema |

```bash
# H2 (no infra)
mvn spring-boot:run -Dspring-boot.run.profiles=demo

# PostgreSQL (start db separately)
docker compose up -d postgres
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

## Verification

```bash
# 31+ unit/integration tests (controllers, sync schedulers, fs reader, sqlite ingestion)
cd backend && mvn test

# TypeScript + Vite production build
cd frontend && npm run build

# End-to-end against demo profile (helper script)
python3 scripts/e2e_smoke.py   # if you keep our /tmp playwright scripts checked-in
```

## Useful endpoints

| Path | Notes |
| --- | --- |
| `POST /api/auth/login`           | bootstrap session |
| `POST /api/nodes/{id}/sync`      | one-shot fan-out: profiles → runs → memory → skills → automations |
| `POST /api/runs/{id}/promote`    | turn a successful run into a Hermes cron job |
| `POST /api/automations`          | create cron via Hermes `/api/jobs` |
| `POST /api/automations/{id}/pause` | pause cron in Hermes |
| `DELETE /api/automations/{id}`   | delete cron in Hermes + mirror DB |
| `PATCH /api/memory/{id}`         | edit memory; writes back to markdown if `localFsHome` set |
| `POST /api/runs/{id}/checkpoints/{cp}/rollback` | proxy Hermes rollback |

## Roadmap (P2 / nice-to-have)

- Live SSE timeline using Hermes `GET /v1/runs/{id}/events`
- Multi-tenant RBAC and per-team workspaces
- ECharts integration in Analytics for richer chart types
- Skill marketplace browsing (vs. just local SKILL.md files)
