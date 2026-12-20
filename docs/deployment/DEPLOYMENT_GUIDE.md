# Deployment Guide — Sentinel AI

## Docker Compose Profiles

Sentinel AI ships with four Compose profiles in `docker-compose.yml` to accommodate both resource-constrained laptops and full containerized deployments:

| Profile | Containers | Use Case |
| :--- | :--- | :--- |
| `infra` | PostgreSQL 16 (5 DBs), Redis 7, Kafka 3.9 (KRaft) | Local dev with `scripts/start-dev.ps1` + `npm run dev` |
| `monitoring` | Prometheus (`:9090`), Grafana (`:3001`) | Platform self-monitoring dashboards |
| `full-stack` | All 6 Java services + Next.js + `infra` + `monitoring` | Containerized staging / clean-machine demo (recommend >= 6 GB Docker RAM) |
| `testing` | Ephemeral `infra` services | Integration & CI verification |

### Starting Self-Monitoring (Prometheus + Grafana)
```bash
docker compose --profile monitoring up -d
```
- **Prometheus:** http://localhost:9090
- **Grafana:** http://localhost:3001 (default `admin` / `sentinel_grafana_dev` — pre-provisioned with *Sentinel AI — Platform Self-Monitoring* dashboard).

### Cloud Readiness Notes (Cloud-Agnostic)
- Each microservice is stateless (JWT + externalized Postgres/Redis/Kafka) and exposes `/actuator/health/liveness`, `/actuator/health/readiness`, and `/actuator/prometheus`.
- Production deployments should run each service's database on managed PostgreSQL instances, inject `JWT_SECRET`, `INTERNAL_SERVICE_TOKEN`, and `GEMINI_API_KEY` from a secrets manager, and set `SENTINEL_SEED_ENABLED=false` on `auth-service`.
