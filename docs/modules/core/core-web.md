# core-web — Global HTTP Concerns (Exceptions + Docs + Probes)

**Gradle:** `:core:core-web` · **Package root:** `dev.thural.quietspace.core.web`
**Dependencies:** `implementation(project(":core:core-shared"))`;
starters (webmvc/actuator/security/rabbitmq/mail/validation/data-jpa/thymeleaf/websocket),
`mapstruct`, `jjwt-api/impl/jackson`, Lombok, `springdoc-openapi-starter-webmvc-ui:3.3.1`.
**ArchUnit:** `CoreWebArchitectureRulesTest` — must NOT depend on `core.data`,
`core.security`, `core.messaging`.

## 1. Responsibilities / Features

Thin edge module for uniform HTTP behavior:

- Global REST error translation: one consolidated `@ExceptionHandler` covering
  19 exception types (`JwtException`, `EntityNotFound`, validation,
  `DataIntegrity`, `BadCredentials`, `AccessDenied`, auth/custom exceptions and
  mail/image failures) mapped by a single pattern-matching `toProblem` mapper
  to the sealed `ApiProblem` hierarchy with the exact `HttpStatus`. Every error
  body has a consistent `{timestamp, status, code, message}` shape;
  `ValidationProblem` adds typed `errors` entries. Internal/DB/mail failures use
  safe generic messages and never leak stack traces or storage details.
- STOMP error bridge: `@MessageExceptionHandler(CustomMessagingException) →
  @SendTo("/error")`.
- OpenAPI/JWT documentation bootstrap (title/version/contact/license,
  `localhost:8080` + `quietspace.live` servers, `bearerAuth` scheme + global
  `SecurityRequirement`).
- Anonymous liveness/smoke probes also allow-listed in `core-security`.

## 2. External API — consumed by other modules / app / clients

Everything here is external by design (no internal services):

| Type | Consumed as |
|---|---|
| `GlobalExceptionHandler` (`@ControllerAdvice`) | Global REST error contract — sealed `ApiProblem` variants (`ValidationProblem`, `AuthProblem`, `NotFoundProblem`, `ConflictProblem`, `InternalProblem`) |
| `MessagingExceptionHandler` (`@Controller`) | WS `/error` contract |
| `OpenApiConfig#customOpenAPI` (`@Configuration`) | Swagger UI bearer-auth documentation |
| `HealthController` (`GET /health → {"status":"UP"}`) | Public unauthenticated liveness probe |
| `HelloController` (`GET /hello → "Hello Backend"`, `GET /hello/get-remote-host`) | Public smoke/debug endpoint |

## 3. Internal / Encapsulated logic

No public services. Encapsulated helpers in `GlobalExceptionHandler`: the
`toProblem(Exception)` mapper, cause-chain traversal for
`ConstraintViolationException`, and generic message sanitization for
infrastructure failures. Validation entries are typed `FieldValidationError`
records (`{field, message}`) that serialize to the legacy
`{"field":"message"}` map shape; `CustomErrorException` carries typed
`List<FieldValidationError>` data instead of `Object`.

## 4. Consumers

`app/quietspace-app` (component scan picks up advice/controllers/OpenAPI).
Depends only on `core-shared`; deliberately isolated from
`core-security/messaging/data` per ArchUnit.
