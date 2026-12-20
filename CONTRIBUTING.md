# Contributing to Sentinel AI

## Engineering Standards
- **Java 21 / Spring Boot 3.5.16 / Spring Cloud 2025.0.3 / Spring AI 1.1.5** — do not introduce snapshot or milestone dependencies.
- **Database Ownership:** Never share tables across microservices. Every schema change must be a versioned Flyway migration (`V{n}__description.sql`).
- **Deterministic vs. AI Separation:** Keep numerical anomaly detection and code-verifiable evaluation checks in pure Java. Never fabricate accuracy scores when ground truth is absent.
- **Secrets:** Never commit `.env` files or API keys. Use environment variables and document new keys in `.env.example`.
- **Testing:** Every new feature or bug fix must include unit tests with mocked `ChatModel` so CI passes without paid Gemini API calls.

## Before Opening a PR
```bash
./mvnw test
cd frontend/sentinel-dashboard && npm run lint && npm run build
docker compose --profile infra config -q
```
