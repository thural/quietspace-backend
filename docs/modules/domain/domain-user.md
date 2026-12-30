# domain-user — Identity, Auth, Social Graph

**Gradle:** `:domain:domain-user` · **Package root:** `dev.thural.quietspace.domain.user`
**Dependencies:** `implementation(core-shared, core-data, core-security, core-messaging)`,
`implementation(domain-photo)` (one-way: user reads photo views),
`implementation(domain-notification)` (user implements notification-owned ports),
`spring-boot-starter-websocket`, `spring-messaging`; `testImplementation(core-web)`.

## 1. Responsibilities / Features

- Account lifecycle: register → activation-code → enable, login (JWT + refresh
  rotation, replay detection), `activateAccount`, `signout`/`logout`,
  `refreshToken`, `resend-code`; publishes `UserRegisteredEvent`.
- Auth outcomes are sealed data: `refreshToken` returns `TokenRefreshResult`
  (`TokenRefreshed` or `RefreshRejected(RejectionReason)` with internal
  `missing_header/blacklisted/invalid/expired/replay_detected` reasons);
  `activateAccount`/`resendActivationToken` return `ActivationResult`
  (`Activated`, `Expired`, `AlreadyActivated`, `InvalidToken`, `ActivationResent`).
  `AuthController` maps outcomes exhaustively: refresh success → 200 tokens,
  rejected → 401 generic message; activation/resend rejections → 400 with message.
- Authentication backing: `UserDetails/Principal` entity, `UserAuthenticationProvider`,
  `UserIamConfig`, `TokenService` (save refresh, blacklist/revoke, `cleanExpiredTokens`
  via `@Scheduled(fixedRate=24h)`).
- Social graph: follow/unfollow/toggle, followers/followings, blocklist
  (`block/unblock`), `removeFollower`, self-follow/block guards; publishes
  `UserFollowed/Unfollowed`, `UserPrivacyChangedEvent`.
- Profile: `ProfileSettings` (bio, `isPrivateAccount`, mute, invites, `blockedUsers`),
  `photoId` sync, patch/delete, search (`UserQuery` criteria API),
  presence (`ONLINE/OFFLINE`), admin list/disable/delete.
- Provider for all user-aware ports (see External API).

## 2. External API — consumed by other modules / app / clients

| Area | Type | Consumed as |
|---|---|---|
| `api/UserQueryPort` (`getUserSummary`, batch `getUsersSummary`, `findUserIdByUsernameOrEmail`, `searchUserIds`) + `api/UserQueryAdapter` + `api/dto/UserSummaryDTO(id,username,displayName,photoId,statusType)` | Public inbound read port | Only cross-domain user read path (used by `PostMapper`, `CommentMapper`, `MessageMapper`, `PostSpecifications`, `PostSecurityService`) |
| `adapter/CurrentUserAdapter` | Implements `core-security.CurrentUserPort` via `SecurityContextHolder` + username lookup | `currentUserId()` for services |
| `adapter/TokenBlacklistAdapter` | Implements `core-security.TokenBlacklistPort` (`isBlacklisted`, `isRevokedByJti`) | Checked by `core-security.JwtFilter` |
| `adapter/UserProfileAdapter` | Implements `core-shared.UserProfilePort` (`setProfilePhoto`) | Called by `domain-photo.PhotoServiceImpl` so photo never depends on user |
| `adapter/WebSocketUserAdapter` | Implements `core-shared.WebSocketUserPort` | Called by `core-messaging` handshake/auth + presence |
| `adapter/UserNotificationAdapter` | Implements notification-owned `NotificationUserPort` (`currentUserId`, `findUsernameById`) | Called by `domain-notification` |
| `auth/controller/AuthController` (`api/v1/auth`: register/authenticate/login/activate/signout/logout/refresh/resend-code) + `auth/dto/{AuthRequest,AuthResponse record(userId,accessToken,refreshToken,refreshTokenId,message),LoginRequest,RegistrationRequest,TokenRequest,TokenResponse}` | REST auth; immutable response snapshot; exhaustive mapping of sealed `TokenRefreshResult`/`ActivationResult` (no partial 200 failure payloads) | Public clients |
| `controller/UserController` (`/api/v1/users`: search/query/get/patch/me/profile/block/online/follow/followers/followings) + `dto/{UserRequest,UserResponse,ProfileSettingsRequest,ProfileSettingsResponse}` | REST users | Authenticated clients |
| `controller/AdminController` (`/api/v1/admin`: list/disable/delete) | REST admin | `ADMIN` role |
| `controller/UserWebSocketController` (`SET_ONLINE_STATUS`, `ONLINE_USERS`) | STOMP | WS clients |
| Published events | `UserRegistered/Followed/Unfollowed`, `UserPrivacyChanged` | Consumed by `domain-notification` listener and `domain-post.PostVisibilityProjector` |

## 3. Internal / Encapsulated logic

| Type | Encapsulated behavior |
|---|---|
| `User` (+ `followings/followers`, `savedPosts`, `photoId`, `ProfileSettings`, follow/block domain methods), `ProfileSettings`, `token/Token`, `UserRepository` (by username/email/searchTerm), `token/TokenRepository` (`existsByToken/Jti`, `findByToken/Jti`, bulk delete expired) | Aggregates + persistence; never imported cross-module (repositories package-private by convention, ArchUnit-enforced) |
| `UserService` / `UserServiceImpl`, `UserMapper`, `UserQuery`, `service/CommonService(_Impl)` (`getSignedUser`) | Business rules + mapping; `AuthService` owns JWT/refresh lifecycle |
| `auth/TokenRefreshResult` (`TokenRefreshed`, `RefreshRejected(RejectionReason)`), `auth/ActivationResult` (`Activated`, `Expired`, `AlreadyActivated`, `InvalidToken`, `ActivationResent`) | Sealed immutable outcome records for auth operations; expected failures are data, not exceptions or partial responses |
| `auth/UserAuthenticationProvider`, `auth/UserIamConfig`, `token/TokenService`, `token/TokenCleanupScheduler` | IAM wiring, token store, expiry purge |
| `audit/ApplicationAuditAware`, `JpaAuditionConfiguration`, `health/UserHealthIndicator` | Auditing + actuator health |

Empty placeholder dirs (`auth/strategy/`, `profile/`, `security/`, `settings/`) carry no types.
