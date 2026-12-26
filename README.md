# QuietSpace Backend

## Project Overview

QuietSpace is a privacy-focused social media platform built as a **Modular Monolith** using Spring Boot 4.2.1, Java 21, and Domain-Driven Design (DDD) with Hexagonal Architecture principles. The architecture enforces strict module boundaries, consumer-owned ports, and event-driven communication — enabling both operational simplicity and future microservice extraction readiness.

## Architecture

### Modular Monolith (Modulith)

The system is organized into **two primary tiers** with strictly enforced boundaries:

```
quietspace-backend/
├── core/                           # Infrastructure tier (zero domain deps)
│   ├── core-shared/                # Base entities, events, utilities, outbox
│   ├── core-data/                  # JPA config, auditing, repositories, Flyway
│   ├── core-web/                   # Exception handling, OpenAPI, pagination
│   ├── core-security/              # JWT filter chain, auth manager, passwords
│   └── core-messaging/             # Event bus, RabbitMQ, STOMP/WebSocket
│
├── domain/                         # Business logic tier (vertical slices)
│   ├── domain-user/                # IAM, authentication, user lifecycle
│   ├── domain-post/                # Posts, polls, saves, reposts, feeds
│   ├── domain-comment/             # Comments, replies, comment reactions
│   ├── domain-reaction/            # Generic reactions on content
│   ├── domain-chat/                # Chat rooms, membership
│   ├── domain-message/             # Messages, read receipts
│   ├── domain-notification/        # Sink: consumes 8+ event types
│   └── domain-photo/               # Leaf: upload, storage, metadata
│
├── app/
│   └── quietspace-app/             # Only executable module (bootJar)
│
├── buildSrc/                       # Build logic as Kotlin code
│   └── conventions/                # Convention plugins (domain, core, test)
│
└── docs/architecture/              # Architecture documentation
    ├── system-architecture-review.md
    ├── modular-architecture-review.md
    ├── modular-architecture-overview.md
    ├── core-modules/core-module-apis.md
    └── domain-modules/domain-module-contracts.md
```

## Dependency Rules (Enforced)

| Direction | Allowed | Enforcement |
|-----------|---------|-------------|
| Domain → Core | ✅ Yes | Gradle `implementation` |
| Domain → Domain | ❌ No | ArchUnit + Gradle |
| Core → Domain | ❌ No | Gradle (no deps declared) |

## Features

### User Management
- Secure authentication/authorization with Spring Security 7
- Email account activation with token-based verification
- Stateless JWT authentication (HS256, issuer/audience validation)
- Refresh token rotation with blacklist on logout
- Role-based permissions (USER, ADMIN)

### Social Interactions
- Posts with text, polls, images, saves, reposts
- Nested comments and replies
- Generic reactions (like, love, haha, wow, sad, angry) on posts/comments
- Follow/unfollow with privacy controls
- Algorithmic feed with visibility projection

### Real-Time Communication
- STOMP over WebSocket with RabbitMQ broker relay
- JWT-authenticated WebSocket connections
- One-to-one and group chat
- Message delivery/read receipts
- Real-time notifications via STOMP topics

### Media Management
- Profile picture and attachment uploads
- Thumbnailator-based compression and resizing
- Database-backed storage with efficient DTO representation

### Observability & Quality
- Structured logging, metrics (Micrometer), health endpoints
- Actuator health probes and Micrometer metrics scraped by Prometheus, with a provisioned Grafana dashboard for HTTP rate/latency, JVM heap, and CPU usage
- Comprehensive test pyramid: unit, slice, integration, ArchUnit
- Static analysis: SpotBugs, PMD, Checkstyle (fail build on violation)
- API docs: OpenAPI 3 (springdoc), AsyncAPI (Springwolf)

## Technology Stack

| Category | Technology |
|----------|------------|
| **Framework** | Spring Boot 4.2.1 |
| **Language** | Java 21 |
| **Build** | Gradle 9.8.0 (Kotlin DSL, convention plugins) |
| **Security** | Spring Security 7, JJWT 0.13.0 |
| **Database** | MySQL 8, JPA/Hibernate 7.4, Flyway |
| **Messaging** | RabbitMQ, STOMP/WebSocket |
| **Serialization** | Jackson 3.x (records, modules) |
| **Mapping** | MapStruct 1.7.0 |
| **Testing** | JUnit 5, Mockito, Testcontainers 2.0.5, ArchUnit |
| **Docs** | springdoc OpenAPI 3, Springwolf AsyncAPI |
| **Containerization** | Docker, Docker Compose |

## Inter-Module Communication

### Consumer-Owned Ports (Synchronous)
Consumer defines the interface; provider implements it.

```
domain-notification (consumer)          domain-post (provider)
├ NotificationPostPort  ◄────── implements ────►  PostNotificationAdapter
```

### Domain Events (Asynchronous)
All events in `core-shared`, published via **Transactional Outbox** → RabbitMQ → idempotent consumers.

| Event | Publisher | Consumers |
|-------|-----------|-----------|
| `UserRegisteredEvent` | domain-user | domain-notification |
| `PostCreatedEvent` | domain-post | domain-notification |
| `CommentCreatedEvent` | domain-comment | domain-notification |
| `ReactionAddedEvent` | domain-reaction | domain-notification |
| `MessageSentEvent` | domain-message | domain-notification, domain-chat |
| `UserFollowedEvent` | domain-user | domain-notification, domain-post (projector) |
| `UserPrivacyChangedEvent` | domain-user | domain-notification |
| `UserDeletedEvent` | domain-user | domain-notification |

## Getting Started

### Prerequisites
- Java 21 (Temurin)
- Gradle 9.8.0 (use the included wrapper `./gradlew`)
- Docker + Docker Compose
- `.env` file at project root (see below)

### Quick Setup

```bash
# 1. Clone
git clone https://github.com/thural/quietspace-backend.git
cd quietspace-backend

# 2. Configure environment
cp .env.example .env  # Edit with your values
# OR: copy the committed .env and adjust passwords/keys

# 3. Start infrastructure containers (RabbitMQ + Mailpit + Prometheus + Grafana)
docker compose -f docker-compose-dev.yml up -d --build

# 4. Export environment variables
set -a && . ./.env && set +a

# 5. Build and run the application
./gradlew :app:quietspace-app:bootRun
```

Expected output ends with:
```
Tomcat started on port 8080 (http) with context path '/'
Started QuietspaceApplication in ... seconds
```

The app will be available at `http://localhost:8080`.

### Verify the application is up

```bash
curl -sS http://localhost:8080/actuator/health
# Expected: {"status":"UP",...}
```

Additional checks:
- `http://localhost:15672` — RabbitMQ management UI (guest / guest)
- `http://localhost:8025` — Mailpit web UI to view sent messages
- `http://localhost:8080/h2-console` — H2 console (dev profile only)
- `http://localhost:3001/d/quietspace-backend-overview` — Grafana overview dashboard (admin / admin)
- `http://localhost:9090/targets` — Prometheus scrape targets

### Stop

Stop the application with `Ctrl+C` (in the Gradle terminal), then stop/remove the containers:
```bash
docker compose -f docker-compose-dev.yml stop
# optional cleanup:
docker compose -f docker-compose-dev.yml rm
```

### Environment Variables (.env)

All variables live in the project root `.env` file. The committed `.env` already contains sensible defaults for dev mode, but you may need to adjust them:

| Variable | Purpose | Default (dev) |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | Active Spring profile | `dev` |
| `SERVER_PORT_NUMBER` | Host port the backend publishes on | `8080` |
| `ADMIN_PASSWORD` | Password for the seeded admin account | `changeme` |
| `JWT_SECRET_KEY` | HMAC secret for signing JWTs | (set in .env, base64-encoded) |
| `ACTIVATION_URL` | URL embedded in account-activation emails | `http://localhost:3000/activate` |
| `MAILDEV_HOST` | SMTP host | `mailpit` |
| `MAILDEV_PORT` | SMTP port | `1025` |
| `DB_USER_USERNAME` | MySQL application user | `quietspace_user` |
| `DB_USER_PASSWORD` | MySQL application user password | `changeme` |
| `DB_HOST_NAME` | Database host | `localhost` |
| `DB_NAME` | Database/schema name | `quietspace` |
| `FRONTEND_HOST` | Frontend host for CORS/link building | `localhost` |
| `FRONTEND_PORT` | Frontend port | `3000` |

> **IntelliJ warning fix** — if IntelliJ reports that Kotlin 2.0.21 does not support JDK 25, run `./gradlew wrapper --gradle-version 9.8.0` (updates wrapper to Kotlin 2.4.10) and reload the project (`File → Reload All Gradle Projects`).

### API Documentation

| Interface | UI | Raw JSON |
|-----------|-----|----------|
| **REST (OpenAPI 3)** | `http://localhost:8080/swagger-ui.html` | `http://localhost:8080/v3/api-docs` |
| **WebSocket/STOMP (AsyncAPI)** | `http://localhost:8080/springwolf/asyncapi-ui.html` | `http://localhost:8080/springwolf/docs` |

## Development

### Running Tests

```bash
# All tests (unit + integration + ArchUnit)
./gradlew test

# Specific module
./gradlew :domain:domain-user:test

# Integration tests only (requires Testcontainers)
./gradlew :app:quietspace-app:integrationTest
```

### Code Quality

```bash
# Static analysis (SpotBugs, PMD, Checkstyle)
./gradlew check

# Format check
./gradlew spotlessCheck

# Architecture rules (ArchUnit)
./gradlew :domain:domain-user:test --tests "*ArchitectureRulesTest"
```

### Adding a New Domain Module
See `docs/guides/migration/adding-domain-module.md` for the complete checklist.

## Documentation

| Document | Description |
|----------|-------------|
| `docs/architecture/system-architecture-review.md` | SOLID adherence, modularity, encapsulation, industry alignment |
| `docs/architecture/modular-architecture-review.md` | Module structure, communication patterns, Gradle enforcement |
| `docs/architecture/modular-architecture-overview.md` | High-level architecture overview |
| `docs/architecture/core-modules/core-module-apis.md` | Core module public APIs and SPIs |
| `docs/architecture/domain-modules/domain-module-contracts.md` | Domain module contracts, ports, events, migrations |
| `docs/guides/usage/usage-guide.md` | Local development startup steps (Option A / Option B) |
| `docs/guides/usage/configuration.md` | Configuration file overview and sync points |
| `docs/architecture/observability.md` | Metrics, health indicators, Grafana dashboards, Prometheus alerting rules |
| `docs/rules/system-rules/06-observability-api.md` | Tracing, metric naming, health, alerts |

## Contributing

1. Fork the repository
2. Create a feature branch (`git checkout -b feature/xyz`)
3. Ensure all quality gates pass: `./gradlew check test`
4. Commit changes with conventional messages (no emojis)
5. Push and create a pull request

## License

This project is licensed under a **Proprietary License**. All rights reserved. See [LICENSE.md](./LICENSE.md).