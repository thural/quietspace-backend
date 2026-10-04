# core-security — HTTP JWT Security Chain

**Gradle:** `:core:core-security` · **Package root:** `dev.thural.quietspace.core.security`
**Dependencies:** `implementation(project(":core:core-shared"))`,
`spring-boot-starter-web/security/data-jpa/validation`, `jjwt-api/impl/jackson:0.13.0`,
`jackson-databind/annotations/core`, `mapstruct`, Lombok.
**ArchUnit:** `CoreSecurityArchitectureRulesTest` — must NOT depend on
`core.web`, `core.messaging`.

## 1. Responsibilities / Features

Stateless HTTP security authority for the platform:

- `SecurityFilterChain`: CORS, cookie-CSRF with ignores (`/api/**`, `/ws/**`,
  `/hello/**`, swagger/springwolf), public matchers (`/ws/**`,
  `/api/v1/auth/**`, `/hello/**`, `actuator/health`, docs), stateless sessions,
  HSTS/CSP/frame/referrer headers, 401/403 handlers, `JwtFilter` ordered before
  `UsernamePasswordAuthenticationFilter`.
- JWT authentication on every request: Bearer extraction → blacklist / JTI-revocation
  checks → `extractUsername` → `UserDetailsService` → `isTokenValid` →
  `SecurityContext` population; `JwtException`/`IllegalArgumentException` swallowed
  to continue the chain unauthenticated.
- 401/403 JSON error model (`ErrorResponse`) with security audit trail.
- Domain-agnostic infra beans: `AuthenticationManager`, `CorsFilter`
  (origins via `custom.cors.allowed-origins`), `BCryptPasswordEncoder`.
  `UserDetailsService` / `DaoAuthenticationProvider` are deliberately deferred to
  `domain-user`.
- DIP ports isolating core from user/token domains (see External API).

## 2. External API — consumed by other modules / app

| Type | Consumed as |
|---|---|
| `SecurityConfig` (`@EnableWebSecurity`, `@EnableMethodSecurity`) → `securityFilterChain` bean | Auto-wired HTTP security chain for the app |
| `SecurityBeans` → `authenticationManager`, `corsFilter`, `passwordEncoder` beans | Injected by `domain-user` auth flows and the app |
| `JwtFilter extends OncePerRequestFilter` (`@Component`) | Ordered into the chain; enforces blacklist/revocation |
| `JwtService implements port.JwtTokenService` (`@Service`) | Canonical JJWT impl (secret/issuer/audience/expiry, `authorities`+`jti` claims); the type `core-messaging.WebSocketConfig` and domain code depend on |
| `JwtAuthEntryPoint implements AuthenticationEntryPoint` | 401 JSON via `SecurityErrorHandler` + `SecurityAuditService.logEvent(AUTH_FAILURE)` |
| `CustomAccessDeniedHandler implements AccessDeniedHandler` | 403 JSON via `SecurityErrorHandler` + `logAccessDenied` (Bearer truncated in logs) |
| `SecurityErrorHandler.handleSecurityError(...)` (static) | Shared JSON writer (`ErrorResponse.of(...)`) reused by entry point + denied handler |
| `port/JwtTokenService` (8-method JWT contract) | Security-owned contract; implemented by `JwtService` in-module |
| `port/TokenBlacklistPort` (`isBlacklisted`, `isRevokedByJti`) | Revocation DIP — implemented by `domain-user.TokenBlacklistAdapter` |
| `port/CurrentUserPort` (`currentUserId → UUID`) | Auth-principal access without leaking `SecurityContext`; implemented by `domain-user.CurrentUserAdapter` |
| `port/AuthenticationProvider` (`loadUserByUsername → UserDetails`) | User-lookup DIP — implemented by `domain-user.UserAuthenticationProvider` (note: distinct from Spring's `AuthenticationProvider` type injected into `SecurityConfig`) |

## 3. Internal / Encapsulated logic

| Type | Encapsulated behavior |
|---|---|
| `JwtService` private plumbing (`getSignInKey`, `extractAllClaims`, `buildToken`) | JJWT key/claims construction; strict issuer/audience validation with warn logs inside `isTokenValid` |
| `JwtFilter#doFilterInternal` early-return paths | No-header / blacklisted / revoked-JTI short-circuits; not an extension point |
| `JwtAuthEntryPoint#extractPrincipal`, `CustomAccessDeniedHandler#extractPrincipal` | Private Bearer-truncation / IP fallback for audit logs |
| `SecurityBeans` CORS allowlists | Hardcoded allowed headers/methods; only origins externalized via property |

Note: a stale `TokenCleanupScheduler.class` may appear under `core-security/bin`
but has no source here — the real scheduler lives in `domain-user/token/`.

## 4. Consumers

- `app/quietspace-app` wires the filter chain and beans.
- `core-messaging.WebSocketConfig` depends on `port/JwtTokenService` for CONNECT auth.
- `domain-user` implements `TokenBlacklistPort`, `CurrentUserPort`, `AuthenticationProvider`
  and consumes `passwordEncoder` / `authenticationManager`.
