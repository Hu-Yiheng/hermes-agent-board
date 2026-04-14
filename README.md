# Hermes Agent Board

Full-stack control plane for managing multiple Hermes nodes and profiles.

## Structure

- `frontend/`: Vue 3 dashboard
- `backend/`: Spring Boot control plane
- `infra/`: local development infrastructure

## Local Development

1. Copy `.env.example` to `.env`
2. Start infrastructure with `docker compose up -d`
3. Start backend from `backend/`
4. Start frontend from `frontend/`

### Backend Profiles

- `local`: uses PostgreSQL on `localhost:5432`
- `demo`: uses in-memory H2 for fast local startup when Docker is unavailable

### Suggested Start Commands

Backend with Docker-backed PostgreSQL:

```bash
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

Backend without Docker:

```bash
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=demo
```

Frontend:

```bash
cd frontend
npm run dev
```

Health check:

```bash
curl http://localhost:8080/actuator/health
```
