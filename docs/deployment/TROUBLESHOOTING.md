# Troubleshooting Guide — Sentinel AI

## 1. `UnsupportedClassVersionError: class file version 65.0 ... recognizes up to 61.0`
- **Cause:** System `PATH` resolves an older JDK 17 before JDK 21.
- **Fix:** Ensure `JAVA_HOME` points to JDK 21 (`jdk-21.x`), or use `.\scripts\start-dev.ps1`, which explicitly prefers `$env:JAVA_HOME\bin\java.exe`.

## 2. `FATAL: password authentication failed for user "sentinel"` on PostgreSQL
- **Cause:** Either a native Windows PostgreSQL service is listening on port `5432`, or `POSTGRES_PASSWORD` in `.env` was edited after the Docker Postgres volume was initialized.
- **Fix:**
  - Sentinel AI defaults Docker Postgres to host port **`5434`** (`POSTGRES_PORT=5434`) to avoid conflicts with native Postgres.
  - If you changed `POSTGRES_PASSWORD` after initial boot, recreate the dev volume (`docker compose --profile infra down -v && docker compose --profile infra up -d --wait`) or run `ALTER USER sentinel WITH PASSWORD '...';` inside `sentinel-postgres`.

## 3. High Memory Usage on 8 GB RAM Machines
- **Fix:** Use the `infra` Docker profile (`docker compose --profile infra up -d`) and launch Java services via `.\scripts\start-dev.ps1`, which bounds every JVM to `-Xms96m -Xmx224m -XX:+UseSerialGC`. Avoid running IntelliJ IDEA simultaneously with all 6 services + Docker on 8 GB RAM.

## 4. `FAILED_PROVIDER` in AI Diagnosis Service
- **Cause:** `GEMINI_API_KEY` is missing, invalid, or quota-exhausted.
- **Fix:** Verify `GEMINI_API_KEY` in `.env` and restart `ai-diagnosis-service`. Deterministic anomaly detection, correlation, and Track A deterministic evaluation continue to operate normally without a Gemini key.
