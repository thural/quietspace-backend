# core-shared — Shared Kernel / Foundation Library

**Gradle:** `:core:core-shared` · **Package root:** `dev.thural.quietspace.core.shared`
**Dependencies:** no project dependencies (bottom of stack). `implementation` only on
Spring Boot starters (webmvc, security, validation, websocket, data-jpa),
`mapstruct`, Lombok.
**ArchUnit:** `CoreSharedArchitectureRulesTest` — must NOT depend on
`core.data`, `core.web`, `core.security`, `core.messaging`.

## 1. Responsibilities / Features

Shared kernel for the whole platform. Provides cross-cutting types every other
module builds on:

- JPA auditing base (`BaseEntity`) and API models (`BaseResponse`, sealed
  `ApiProblem` variants, `ErrorResponse`, `FieldValidationError`).
- RBAC / domain vocabulary enums (`Role`, `Permission`, `StatusType`,
  `ReactionType` with legacy lowercase wire values `like`/`dislike`,
  `EntityType`, `EmailTemplateName`).
- Full exception taxonomy mapped by `core-web/GlobalExceptionHandler`.
- Transactional outbox + inbox (exactly-once eventing): `DomainEvent`,
  `EventSerializer`, `TransactionalEventPublisher`, `OutboxEvent(+Repository)`,
  `ProcessedEvent(+Repository)`.
- Domain event vocabulary: `UserRegistered/Followed/Unfollowed/PrivacyChanged`,
  `PostCreated`, `CommentCreated`, `MessageSent`, `ReactionAdded`, plus `EmailEvent`.
- Async email via RabbitMQ with profile-gated providers (SMTP for `dev,testcontainers`,
  Resend HTTP for `staging,prod`).
- JWT creation/validation (`JwtTokenService` + impl), security audit logging,
  image compression, pagination helpers (`PagingProvider`, `PageUtils`),
  JPA `OffsetDateTimeProvider`.
- Dependency-inversion ports owned here, implemented by `domain-user`
  (see External API).
- Thymeleaf templates `templates/activate_account.{html,txt}` for account activation.

## 2. External API — consumed by other modules / app

Everything in this module is importable by design (no `api/` split; package name
is the contract).

| Area | Type | Consumed as |
|---|---|---|
| `entity/BaseEntity` | `@MappedSuperclass` UUID PK + `@Version` + `createdBy/updatedBy/createDate/updateDate` | Extend for all JPA entities |
| `model/BaseResponse` | DTO id/version/audit fields | Extend for all `*Response` DTOs |
| `model/ApiProblem` sealed interface + `ValidationProblem`, `AuthProblem`, `NotFoundProblem`, `ConflictProblem`, `InternalProblem`; `model/ErrorResponse`; `model/FieldValidationError` | REST API problem bodies (consistent `timestamp/status/code/message`; validation carries typed field errors), security filter error body, and typed validation field errors (serialized as legacy single-entry maps) | Built by `core-web/GlobalExceptionHandler` + `core-security/SecurityErrorHandler` |
| `enums/Role`, `Permission`, `StatusType`, `ReactionType`, `EntityType`, `EmailTemplateName` | Domain language; `ReactionType` accepts case-insensitive input and emits lowercase wire values | RBAC checks, reaction handling, presence, templates |
| `exception/*` (12 types: `CustomErrorException`, `CustomDataNotFoundException`, `ActivationTokenException`, `OperationNotPermittedException`, `UnauthenticatedException`, `UnauthorizedException`, `ImageUploadException`, `UnsupportedImageTypeException`, `CustomParameterConstraintException`, `CustomMessagingException`, `CustomSocketException`, `UserNotFoundException`) | Error taxonomy | Thrown by domain services, translated by `GlobalExceptionHandler` |
| `event/DomainEvent` + 8 concrete events + `EmailEvent` | Event contracts | Published via `TransactionalEventPublisher`, consumed by `domain-notification`, `domain-post.PostVisibilityProjector` |
| `event/EventSerializer` | Jackson `serialize/deserialize` for `DomainEvent` | Outbox payload (de)serialization |
| `event/TransactionalEventPublisher` (`publish`, `publishFromEntity`) | Outbox writer (same TX) | Injected by domain services instead of direct RabbitMQ sends |
| `event/OutboxEvent`, `OutboxEventRepository` (`findUnpublishedEvents`, `findByAggregate`, `findOldPublishedEvents`) | Outbox table access | Polled by relay/publisher infra |
| `event/ProcessedEvent`, `ProcessedEventRepository` (`existsByEventId`) | Idempotency inbox | Checked by all `@EventListener` consumers |
| `ports/UserProfilePort` (`currentUserId`, `setProfilePhoto`) | DIP port | Implemented by `domain-user.UserProfileAdapter`; lets `domain-photo` sync avatar without depending on user |
| `ports/WebSocketUserPort` (`currentUserId`, `userIdForUsername`, `userForId`, `setOnlineStatus`) | DIP port | Implemented by `domain-user.WebSocketUserAdapter`; consumed by `core-messaging` handshake/auth |
| `security/JwtTokenService` (interface) | JWT contract (`generateToken/RefreshToken`, `isTokenValid/Expired`, `extract*`) | Legacy/shared contract; canonical impl used at runtime is `core-security.JwtService` |
| `security/AuthenticationProvider` (`loadUserByUsername`) | Minimal user-lookup contract | Implemented by `domain-user.UserAuthenticationProvider` |
| `service/EmailService` (`sendHtmlEmail`) | Email abstraction | Injected by `EmailEventConsumer`, notification flows |
| `service/SecurityAuditService` | Masked `SECURITY_AUDIT` logging (login/logout/refresh/registration/activation/access-denied) | Called by `core-security` entry point / denied handler |
| `service/impl/EmailEventPublisher` | Publishes `EmailEvent` to `email.exchange` / `email.send` | Called instead of sending mail synchronously |
| `util/ImageCompressionUtil` | Thumbnailator compress-to-target-size | Used by `domain-photo` |
| `util/OffsetDateTimeProvider`, `util/PageUtils` (`pageFromList`), `util/PagingProvider` (`buildPageRequest`, defaults `0/25/createDate DESC`, cap 1000) | Auditing + pagination helpers | Used by services/controllers |

## 3. Internal / Encapsulated logic

Not part of the contract; callers should depend on the interfaces above:

| Type | Encapsulated behavior |
|---|---|
| `security/JwtTokenServiceImpl` | JJWT HS256 mechanics: secret decode, issuer/audience/expiry checks, `authorities` claim, `jti`; prefer `core-security.JwtService` at runtime |
| `service/impl/SmtpEmailService` (`@Profile(dev,testcontainers)`, `@Async("emailExecutor")`) | `JavaMailSender` + Thymeleaf HTML rendering |
| `service/impl/ResendEmailService` (`@Profile(staging,prod)`) | Resend HTTP API via `RestClient POST /emails` |
| `service/impl/EmailEventConsumer` (`@RabbitListener(email.queue)`) | Listener wiring → delegates to `EmailService`; never called directly |
| `util/ImageCompressionUtil` private loop | Iterative quality/scale search (`compressImageWithImprovedQuality`, `calculateOptimalScale`) |

## 4. Consumers

All `core-*` modules (`core-data`, `core-security`, `core-web`, `core-messaging`),
all `domain-*` modules, and `app/quietspace-app` depend on `core-shared`.
