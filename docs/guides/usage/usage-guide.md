# QuietSpace Backend — Usage Guide (Local Development)

This guide explains how to start and run the QuietSpace backend locally for development and debugging.

It covers two approaches:

- **A. Minimal Docker + local Gradle** — run only the required infrastructure containers (RabbitMQ, Mailpit) and the application via Gradle on your host.
- **B. Full Docker Compose** — run the entire stack (backend, database, mailpit, RabbitMQ, Prometheus, Grafana) via Docker Compose.

---

## Prerequisites

| Tool         | Version          | Notes                                                                                              |
|--------------|------------------|----------------------------------------------------------------------------------------------------|
| Java         | 21 ( Temurin )   | JDK 21 is used; the Gradle toolchain provisions it automatically.                                  |
| Gradle       | 9.8.0            | Use the included wrapper (`./gradlew`).                                                            |
| Docker       | latest           | Required for both options (containers).                                                            |
| Docker Compose | v2 (`docker compose`) | Required for Option B only.                                                                      |
| IDE (optional) | IntelliJ IDEA  | Recommended; reload Gradle projects after wrapper upgrades.                                        |

> **IntelliJ warning fix** — if IntelliJ reports that Kotlin 2.0.21 does not support JDK 25, run `./gradlew wrapper --gradle-version 9.8.0` (updates wrapper to Kotlin 2.4.10) and reload the project (`File → Reload All Gradle Projects`).

---

## Environment variables (`.env`)

All variables live in the project root `.env` file. The committed `.env` already contains sensible defaults, but you may need to adjust them for your local environment.

| Variable                | Used in                              | Purpose                                                                                                          | Required? |
|-------------------------|--------------------------------------|------------------------------------------------------------------------------------------------------------------|-----------|
| `SPRING_PROFILES_ACTIVE` | `application.yml`                    | Active Spring profile. Use `dev`.                                                                               | Recommended |
| `SERVER_PORT_NUMBER`    | host port mapping (compose)           | Host port the backend is published on (container always listens on `8080`).                                      | Optional  |
| `ADMIN_PASSWORD`        | `application.yml` (`spring.custom.admin-password`) | Password for the seeded admin account.                                                                          | **Required** |
| `JWT_SECRET_KEY`        | `application.yml` (`security.jwt.secret-key`) | HMAC secret for signing JWTs.                                                                                   | **Required** |
| `ACTIVATION_URL`        | `application.yml` (`mailing.frontend.activation-url`) | URL embedded in account-activation emails. `http://localhost:3000/activate` is the default.                     | Required for email activation |
| `MAILDEV_HOST`          | `application.yml` (`spring.mail.host`) | SMTP host. **Must be set** — startup fails if missing. Defaults to `mailpit` when using dev containers.          | **Required** |
| `MAILDEV_PORT`          | `application.yml` (`spring.mail.port`) | SMTP port. Defaults to `1025`.                                                                                  | Required  |
| `DB_HOST_NAME`          | `application-dev.yml` (JDBC URL)     | Database host. Defaults to `localhost`.                                                                         | Optional  |
| `DB_NAME`               | `application-dev.yml` (JDBC URL)     | Database/schema name. Defaults to `quietspace`.                                                                 | Optional  |
| `DB_USER_USERNAME`      | `application-dev.yml` (datasource)   | MySQL application user. No default.                                                                             | **Required** |
| `DB_USER_PASSWORD`      | `application-dev.yml` (datasource)   | MySQL application user password. No default.                                                                    | **Required** |
| `FRONTEND_HOST`         | `application-dev.yml` (`application.urls.frontend`) | Frontend host for CORS/link building. Defaults to `localhost`.                                                  | Optional  |
| `FRONTEND_PORT`         | `application-dev.yml` (`application.urls.frontend`) | Frontend port. Defaults to `3000`.                                                                              | Optional  |

### Infrastructure variables (`.env` for Docker Compose)

| Variable                | Used in                              | Purpose                                                                                                          |
|-------------------------|--------------------------------------|------------------------------------------------------------------------------------------------------------------|
| `DB_ROOT_PASSWORD`      | `docker-compose-dev.yml` → `MYSQL_ROOT_PASSWORD` | MySQL root password (container init).                                                                            |
| `DB_NAME`               | `docker-compose-dev.yml` → `MYSQL_DATABASE` | Database created on first start.                                                                                 |
| `DB_USER_USERNAME`      | `docker-compose-dev.yml` → `MYSQL_USER` | MySQL non-root user created on first start.                                                                      |
| `DB_USER_PASSWORD`      | `docker-compose-dev.yml` → `MYSQL_PASSWORD` | Password for that user.                                                                                          |
| `MAILDEV_PORT`          | `docker-compose-dev.yml`             | Host port mapped to Mailpit SMTP (`1025`).                                                                       |
| `SERVER_PORT_NUMBER`    | `docker-compose-dev.yml`             | Host port mapped to the backend container's `8080`.                                                              |

> The `application-prod.yml`, `application-k8s.yml`, and frontend/k8s profiles reference additional variables (`DB_URL`, `MYSQL_USER`, `MYSQL_PASSWORD`, `FRONTEND_URL`, `BACKEND_PORT`) that are **not** needed for dev mode. They are only used by production/k8s manifests.

---

## Option A — Minimal Docker (RabbitMQ + Mailpit) + local Gradle run

Use this when you want to develop/debug the application on your host machine and only need containers for the messaging and mail services. The MySQL database can be embedded H2 (dev profile default) or a local MySQL container.

### 1. Start the infrastructure containers

The easiest way is to use the pre-configured dev compose file:

```bash
docker compose -f docker-compose-dev.yml up -d --build
```

This starts:
- **RabbitMQ** (`quietspace-rabbitmq`) on ports `5672` (AMQP) and `15672` (management UI)
- **Mailpit** (`quietspace-mailpit`) on ports `1025` (SMTP) and `8025` (web UI)
- **Prometheus** (`quietspace-prometheus`) on port `9090`
- **Grafana** (`quietspace-grafana`) on port `3001`, with the provisioned **QuietSpace Backend Overview** dashboard

Verify they are running:

```bash
docker compose -f docker-compose-dev.yml ps
```

> If you need a MySQL container as well, start it separately (see Step 2 below) or the app will use the embedded H2 database with `spring.h2.console.enabled=true` at `http://localhost:8080/h2-console`.

### 2. (Optional) Start a MySQL container

If you prefer a real MySQL database instead of the embedded H2, start a container:

```bash
docker run -d --name quietspace-dev-mysql \
  -e MYSQL_ROOT_PASSWORD=rootpassword \
  -e MYSQL_DATABASE=quietspace \
  -e MYSQL_USER=quietspace_user \
  -e MYSQL_PASSWORD=userpassword \
  -p 3306:3306 \
  mysql:8.0
```

Wait until it is ready (logs show `ready for connections`):

```bash
docker logs -f quietspace-dev-mysql
```

### 3. Export environment variables from `.env`

The application reads variables from the `.env` file. Export them into your shell:

```bash
cd /path/to/quietspace-backend
set -a && . ./.env && set +a   # export all variables into the shell
```

> On macOS/Linux use `source .env` or `export $(grep -v '^#' .env | xargs)`.  
> The `set -a` / `. ./.env` / `set +a` pattern works on Bash and Windows Subsystem for Linux.

### 4. Build and run the application

```bash
./gradlew :app:quietspace-app:bootRun --console=plain
```

> The first build may take several minutes to download dependencies and compile. Subsequent runs are incremental.

Expected output ends with:

```
Tomcat started on port 8080 (http) with context path '/'
Started QuietspaceApplication in ... seconds
```

The app will be available at `http://localhost:8080`.

### 5. Verify the application is up

```bash
curl -sS http://localhost:8080/actuator/health
# Expected: {"status":"UP",...}
```

Additional checks:

```bash
# Health endpoints (require authorization for some)
curl -sS http://localhost:8080/actuator/prometheus   # metrics endpoint
curl -sS http://localhost:8080/actuator/health       # liveness/readiness

# RabbitMQ management UI
open http://localhost:15672   # guest / guest

# Mailpit web UI
open http://localhost:8025    # view sent messages

# Prometheus targets and Grafana dashboard (observability stack)
open http://localhost:9090/targets
open http://localhost:3001/d/quietspace-backend-overview   # admin / admin
```

### 6. Stop (Option A)

Stop the application with `Ctrl+C` (in the Gradle terminal), then stop/remove the containers:

```bash
docker compose -f docker-compose-dev.yml stop
# optional cleanup:
docker compose -f docker-compose-dev.yml rm
```

---

## Option B — Full Docker Compose stack

Runs database, backend, frontend, mailpit, RabbitMQ, Prometheus, and Grafana together.

### 1. Prepare the environment file

The Compose file references `./.env` relative to the Compose file directory. Ensure the `.env` file is present at the project root (it should already be committed).

```bash
cp .env docker-compose-dev.yml.env  # if compose file references a custom name
```

### 2. Create the external Docker network (if not already created)

The Compose file attaches services to an **external** network `quietspace-dev-network` that must pre-exist:

```bash
docker network create quietspace-dev-network
```

### 3. Start the stack

Run from the project root so the build context resolves correctly:

```bash
docker compose -f docker-compose-dev.yml up -d --build
```

Add the dev override (enables JDWP debug port `5005`) if desired:

```bash
docker compose -f docker-compose-dev.yml \
       -f docker-compose-dev.override.yaml up -d --build
```

### 4. Verify

```bash
docker compose -f docker-compose-dev.yml ps
curl -s -o /dev/null -w "%{http_code}\n" http://localhost:8080/actuator/health
# Expected: 200
```

### 5. Stop (Option B)

```bash
docker compose -f docker-compose-dev.yml down
# keep the database volume data:
#   docker compose -f docker-compose-dev.yml down --volumes remove everything including volumes (DESTROYS data):
#   docker compose -f docker-compose-dev.yml down -v
```

---

## API documentation (live while running)

| Type        | UI view                                                            | Raw JSON                                                    |
|-------------|--------------------------------------------------------------------|-------------------------------------------------------------|
| REST (springdoc) | `http://localhost:8080/swagger-ui.html`                        | `http://localhost:8080/v3/api-docs`                       |
| WebSocket (Springwolf) | `http://localhost:8080/springwolf/asyncapi-ui.html`          | `http://localhost:8080/springwolf/docs`                   |

These are available only while the application is running.

---

## Troubleshooting

| Symptom                                              | Fix                                                                                                                    |
|------------------------------------------------------|------------------------------------------------------------------------------------------------------------------------|
| `Could not resolve placeholder 'MAILDEV_HOST'`       | Export `.env` variables: `set -a && . ./.env && set +a` (Option A, step 3).                                           |
| Port `15672` / `1025` / `8080` already allocated   | Stop the conflicting container or reuse it; do not start a second one on the same host port.                          |
| `network quietspace-dev-network not found`           | Create it: `docker network create quietspace-dev-network` before `docker compose up`.                                  |
| `Compose cannot find .env`                           | Ensure the `.env` file exists at the project root.                                                                   |
| `Database connection refused`                        | If using MySQL container, confirm it is healthy (`docker logs quietspace-dev-mysql`). If using H2, ensure `spring.h2.console.enabled=true` in dev profile. |
| `H2 console returns 403 / X-Frame-Options DENY`     | The console is only open when `spring.h2.console.enabled=true` (default in dev profile). Access at `http://localhost:8080/h2-console`. |
| `Email not arriving in Mailpit`                      | Verify `MAILDEV_HOST` / `MAILDEV_PORT` are set correctly and the `bootRun` process has picked up the `.env` export. |
| IntelliJ: "Kotlin 2.0.21 does not support JDK newer than 25" | Run `./gradlew wrapper --gradle-version 9.8.0` and reload the Gradle project.                                       |

---

## Quick-start checklist (one-command setup)

If the dev containers are already running (RabbitMQ, Mailpit), and the `.env` file is present with correct values, you can start the app with:

```bash
set -a && . ./.env && set +a
./gradlew :app:quietspace-app:bootRun
```

Then open:

- `http://localhost:8080/actuator/health` — should return `UP`
- `http://localhost:8080/h2-console` — H2 console (dev profile only)
- `http://localhost:8025` — Mailpit to view sent activation emails
- `http://localhost:15672` — RabbitMQ management UI
- `http://localhost:3001/d/quietspace-backend-overview` — Grafana overview dashboard (`admin` / `admin`; see `docs/architecture/observability.md` for provisioning and manual setup)
- `http://localhost:9090/targets` — Prometheus scrape targets