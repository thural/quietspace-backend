# Configuration Guide

## Overview

QuietSpace uses a layered configuration system with `.env` as the single source of truth for environment-specific values. Configuration files are split by profile (dev/prod) to handle the differences between local development and Docker/production environments.

## Configuration Files

| File | Purpose | Environment |
|---|---|---|
| `.env` | Environment variables (single source of truth) | Both |
| `application.yml` | Base configuration (shared) | Both |
| `application-dev.yml` | Local development overrides | Dev only |
| `application-prod.yml` | Docker/production overrides | Prod only |

## Configuration Flow

```
                    ┌─────────────────┐
                    │     .env        │
                    │ (env variables) │
                    └────────┬────────┘
                             │
                ┌──────────────┴──────────────┐
                ▼                             ▼
      ┌─────────────────┐           ┌─────────────────┐
      │ application.yml │           │ application.yml │
      │   (base config) │           │   (base config) │
      └────────┬────────┘           └────────┬────────┘
              │                             │
              ▼                             ▼
      ┌─────────────────┐           ┌─────────────────┐
      │ application-    │           │ application-    │
      │   dev.yml       │           │   prod.yml      │
      └─────────────────┘           └─────────────────┘
              │                             │
              ▼                             ▼
      ┌─────────────────┐           ┌─────────────────┐
      │ Local Dev       │           │ Docker/Prod     │
      │ (localhost)     │           │ (service names) │
      └─────────────────┘           └─────────────────┘
```

## Environment Variables (`.env`)

All variables live in the project root `.env` file. The committed `.env` already contains sensible defaults for both dev and prod modes.

### Variables consumed by the Spring Boot application

| Variable | Used in | Purpose | Required? |
|---|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `application.yml` | Active Spring profile. Use `dev`. Defaults to `dev` if unset. | Recommended |
| `SERVER_PORT_NUMBER` | host port mapping (compose) | Host port the backend is published on (container always listens on `8080`). | Optional |
| `ADMIN_PASSWORD` | `application.yml` (`spring.custom.admin-password`) | Password for the seeded admin account. | **Required** |
| `JWT_SECRET_KEY` | `application.yml` (`security.jwt.secret-key`) | HMAC secret for signing JWTs. | **Required** |
| `ACTIVATION_URL` | `application.yml` (`mailing.frontend.activation-url`) | URL embedded in account-activation emails. | Required for email activation |
| `MAILDEV_HOST` | `application.yml` (`spring.mail.host`) | SMTP host. **Must be set** — startup fails if missing. | **Required** |
| `MAILDEV_PORT` | `application.yml` (`spring.mail.port`) | SMTP port. | Required |
| `DB_HOST_NAME` | `application-dev.yml` (JDBC URL) | Database host. Defaults to `localhost`. | Optional |
| `DB_NAME` | `application-dev.yml` (JDBC URL) | Database/schema name. Defaults to `quietspace`. | Optional (compose needs it) |
| `DB_USER_USERNAME` | `application-dev.yml` (datasource) | MySQL application user. No default. | **Required** |
| `DB_USER_PASSWORD` | `application-dev.yml` (datasource) | MySQL application user password. No default. | **Required** |
| `FRONTEND_HOST` | `application-dev.yml` (`application.urls.frontend`) | Frontend host for CORS/link building. Defaults to `localhost`. | Optional |
| `FRONTEND_PORT` | `application-dev.yml` (`application.urls.frontend`) | Frontend port. Defaults to `3000`. | Optional |

### Variables consumed by the Docker / MySQL infrastructure

| Variable | Used in | Purpose |
|---|---|---|
| `DB_ROOT_PASSWORD` | `docker-compose-dev.yml` → `MYSQL_ROOT_PASSWORD` | MySQL root password (container init). |
| `DB_NAME` | `docker-compose-dev.yml` → `MYSQL_DATABASE` | Database created on first start. |
| `DB_USER_USERNAME` | `docker-compose-dev.yml` → `MYSQL_USER` | MySQL non-root user created on first start. |
| `DB_USER_PASSWORD` | `docker-compose-dev.yml` → `MYSQL_PASSWORD` | Password for that user. |
| `MAILDEV_PORT` | `docker-compose-dev.yml` | Host port mapped to Mailpit SMTP (`1025`). |
| `SERVER_PORT_NUMBER` | `docker-compose-dev.yml` | Host port mapped to the backend container's `8080`. |

> The `application-prod.yml`, `application-k8s.yml`, and frontend/k8s profiles reference additional variables (`DB_URL`, `MYSQL_USER`, `MYSQL_PASSWORD`, `FRONTEND_URL`, `BACKEND_PORT`) that are **not** needed for dev mode. They are only used by production/k8s manifests.

## Profile-Specific Configuration

### Development Profile (`application-dev.yml`)

| Setting | Value | Purpose |
|---|---|---|
| `datasource.url` | `jdbc:mysql://localhost:3306/quietspace` | Hardcoded for local MySQL |
| `mail.host` | `localhost` | Hardcoded for local MailDev |
| `mail.port` | `1025` | Hardcoded for local MailDev |
| `jpa.hibernate.ddl-auto` | `update` | Auto-update schema |
| `flyway.enabled` | `false` | Disable migrations (use ddl-auto) |
| `server.port` | `8080` | Fixed port |
| `devtools.livereload` | `true` | Enable live reload |
| `logging.level.root` | `INFO` | Logging level |

### Production Profile (`application-prod.yml`)

| Setting | Value | Purpose |
|---|---|---|
| `datasource.url` | `jdbc:mysql://${DB_HOST_NAME}:${DB_PORT_NUMBER}/${DB_NAME}` | Read from .env |
| `jpa.hibernate.ddl-auto` | `validate` | Validate schema only |
| `flyway.enabled` | `true` | Enable migrations |
| `flyway.baseline-on-migrate` | `true` | Baseline on first migration |
| `hikari.maximum-pool-size` | `5` | Connection pool size |
| `server.port` | `${SERVER_PORT_NUMBER}` | Read from .env |

## Sync Requirements

### Critical Sync Points

These values MUST be kept in sync across files to avoid connection failures:

#### 1. Database Credentials

| Location | Variable | Must Match |
|---|---|---|
| `.env` | `DB_USER_USERNAME` | `DB_USER_USERNAME` in `.env` |
| `.env` | `DB_USER_PASSWORD` | `DB_USER_PASSWORD` in `.env` |
| `docker-compose-dev.yml` | `MYSQL_USER` | `DB_USER_USERNAME` in `.env` |
| `docker-compose-dev.yml` | `MYSQL_PASSWORD` | `DB_USER_PASSWORD` in `.env` |
| `application-dev.yml` | `datasource.username` | `DB_USER_USERNAME` in `.env` |
| `application-dev.yml` | `datasource.password` | `DB_USER_PASSWORD` in `.env` |
| `application-prod.yml` | `datasource.username` | `DB_USER_USERNAME` in `.env` |
| `application-prod.yml` | `datasource.password` | `DB_USER_PASSWORD` in `.env` |

#### 2. Database Hostname

| Location | Variable | Must Match |
|---|---|---|
| `.env` | `DB_HOST_NAME` | Docker service name `quietspace-monolith-db` |
| `application-prod.yml` | `datasource.url` | Uses `${DB_HOST_NAME}` from `.env` |
| `application-dev.yml` | `datasource.url` | Hardcoded `localhost` (not from `.env`) |

#### 3. Mail Server

| Location | Variable | Must Match |
|---|---|---|
| `.env` | `MAILDEV_HOST` | Docker service name `mailpit` |
| `application.yml` | `spring.mail.host` | Uses `${MAILDEV_HOST}` from `.env` |
| `application-dev.yml` | `spring.mail.host` | Hardcoded `localhost` (overrides base) |

#### 4. Ports

| Location | Variable | Must Match |
|---|---|---|
| `.env` | `DB_PORT_NUMBER` | `3306` in docker-compose.yaml |
| `.env` | `SERVER_PORT_NUMBER` | `8080` in docker-compose.yaml |
| `.env` | `MAILDEV_PORT` | `1025` in docker-compose.yaml |
| `.env` | `FRONTEND_PORT` | `3000` (used in application.yml) |

#### 5. Observability (Actuator + Prometheus + Grafana)

| Location | Variable | Must Match / Purpose |
|---|---|---|
| `application.yml` | `management.endpoints.web.exposure.include` | Must include `health,metrics,prometheus` (default in dev) |
| `application.yml` | `management.endpoint.health.show-details` | Set to `when-authorized` in prod; `always` in dev |
| `application.yml` | `management.metrics.distribution.percentiles-histogram.http.server.requests` | Must be `true` so HTTP latency panels (`histogram_quantile` over `http_server_requests_seconds_bucket`) return data |
| `.env` | `ACTIVATION_URL` | Must match frontend URL (`http://localhost:3000/activate` default) |
| `docker-compose-dev.yml` | Prometheus `scrape_configs.targets` | Must reference `host.docker.internal:8080` for host-mode dev |
| `docker-compose-dev.yml` | Grafana dashboards | Must have `host.docker.internal` access for dev profiling |
| `docker-compose-dev.yml` | Grafana provisioning mount | `./monitoring/grafana/provisioning` → `/etc/grafana/provisioning:ro`; dashboard JSON lives in `monitoring/grafana/provisioning/dashboards/` |

**Important:** The Observability stack (Actuator, Prometheus, Grafana) is documented in detail in `docs/architecture/observability.md` (including the provisioned dashboard, panels, queries, and manual setup steps) and the rulebook `docs/rules/system-rules/06-observability-api.md`. This section only captures the configuration sync points; consult those files for dashboard definitions, alerting rules, and metric naming conventions.

### Common Configuration Errors

#### Error: `Could not resolve placeholder 'MAILDEV_HOST'`

**Cause:** You ran the app via Gradle without exporting `.env`. Use `set -a && . ./.env && set +a` first (see Usage Guide, Option A, step 3).

**Fix:**
```bash
set -a && . ./.env && set +a
./gradlew bootRun
```

#### Error: `Prometheus cannot scrape /actuator/prometheus`

**Cause:** Actuator endpoints are not exposed, or the profile is wrong.

**Fix:**
```bash
# Ensure .env has:
SPRING_PROFILES_ACTIVE=dev

# And application.yml exposes the endpoint:
management:
  endpoints:
    web:
      exposure:
        include: health,metrics,prometheus
```

#### Error: `HighErrorRate` alert firing in dev

**Cause:** Dev profile has 100% trace sampling; metric counts are higher than prod.

**Fix:** Adjust `management.tracing.sampling.probability` in `application-dev.yml` if needed (default `1.0` is dev-appropriate).

## Docker Compose Configuration

The project uses `docker-compose-dev.yml` at the project root for local development (RabbitMQ, Mailpit, Prometheus, Grafana). A full production stack is defined in `docker-compose.yaml` (to be created for production deployments).

### Service Dependencies

```
quietspace-monolith-db (MySQL)
        │
        ▼ (service_healthy)
quietspace-monolith (Spring Boot)
        │
        ├──▶ quietspace-frontend
        ├──▶ mail-dev
        ├──▶ prometheus
        └──▶ grafana
```

### Health Checks

| Service | Check | Interval | Timeout | Retries |
|---|---|---|---|---|
| `quietspace-monolith-db` | `mysqladmin ping` | 5s | 5s | 10 |
| `quietspace-monolith` | `wget /actuator/health` | 10s | 5s | 5 |
| `quietspace-prometheus` | `wget http://localhost:9090/-/healthy` | 15s | 5s | 3 |
| `quietspace-grafana` | `curl http://localhost:3001/api/health` | 15s | 5s | 3 |

### Environment File Paths

| Service | `env_file` Path | Resolves To |
|---|---|---|
| `quietspace-monolith-db` | `../../.env` | Project root `.env` |
| `quietspace-monolith` | `../../.env` | Project root `.env` |
| `quietspace-prometheus` | `./prometheus.yml` | `prometheus.yml` at project root |
| `quietspace-grafana` | `./monitoring/grafana/provisioning` | Grafana provisioning dir |

## Running with Different Profiles

### Local Development (Dev Profile)

```bash
# Ensure .env has:
SPRING_PROFILES_ACTIVE=dev

# Run from IDE or:
./gradlew bootRun
```

### Docker (Prod Profile)

```bash
# Ensure .env has:
SPRING_PROFILES_ACTIVE=prod
DB_HOST_NAME=quietspace-monolith-db
MAILDEV_HOST=mailpit
FRONTEND_HOST=quietspace-frontend

# Run from project root:
docker compose -f docker-compose.yaml up -d
```

### Override Environment Variables

```bash
# Override specific variables:
DB_HOST_NAME=my-custom-db docker compose -f docker-compose.yaml up -d

# Or create a .env.local file (not committed to git)
```

## Security Notes

- Never commit `.env` file to git (it's in `.gitignore`)
- Use strong passwords for production
- Rotate `JWT_SECRET_KEY` periodically
- Use a secrets manager for production deployments
- K8s secrets should NOT be committed to the repository
- Actuator endpoints should be exposure-limited: `health, metrics, prometheus` only; never `info` or `trace` in prod

---

## Further Reading

- **Observability setup**: `docs/architecture/observability.md` — metrics, health indicators, Grafana dashboards, Prometheus alerting rules.
- **API contracts**: `docs/rules/system-rules/06-observability-api.md` — tracing, metric naming, health, alerts.
- **Usage guide**: `docs/guides/usage/usage-guide.md` — local development startup steps (Option A / Option B).
- **Module APIs**: `docs/architecture/core-modules/core-module-apis.md` — per-module metric registration pattern.