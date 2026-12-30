# domain-notification — Sink + Event Fan-out

**Gradle:** `:domain:domain-notification` · **Package root:** `dev.thural.quietspace.domain.notification`
**Dependencies:** `implementation(core-shared, core-data, core-messaging)`,
`spring-boot-starter-websocket`, `spring-messaging`, actuator;
`testImplementation(domain-user, core-security)`. Zero domain dependencies —
sink module; all cross-domain data arrives via consumer-owned ports and events.

## 1. Responsibilities / Features

Cross-domain notification sink:

- Handles registration/follow/comment/reaction/message flows via
  `NotificationEventListener` (`@EventListener` for `UserRegistered/PostCreated/`
  `CommentCreated/ReactionAdded/MessageSent/UserFollowed`; idempotent via
  `ProcessedEvent` check by `eventId`).
- Owner resolution via ports (post/comment/user) without depending on providers.
- Persistence + realtime push (`convertAndSendToUser` + `UNREAD_COUNT`), pending
  counts, mark-read/seen, get-all/byType.
- Activation-email trigger (via email event path). No `api/` query port —
  notifications are consumed via REST/WS, not cross-domain reads.

## 2. External API — consumed by other modules / app / clients

| Area | Type | Consumed as |
|---|---|---|
| `port/NotificationUserPort` (`currentUserId`, `findUsernameById`) — consumer-owned, implemented by `domain-user.UserNotificationAdapter` | Driven port (this module owns, user implements) | Called by `NotificationServiceImpl`/`EventListener` |
| `port/NotificationPostPort` (`findPostOwnerId`) — consumer-owned, implemented by `domain-post.PostNotificationAdapter` | Driven port | Post-owner lookup |
| `port/NotificationCommentPort` (`findCommentOwnerId`) — consumer-owned, implemented by `domain-comment.CommentNotificationAdapter` | Driven port | Comment-owner lookup |
| `controller/NotificationController` (`/api/v1/notifications`: seen/get/byType/count-pending/mark-read/process/process-reaction) + `dto/NotificationResponse` record (`id/version/createDate/updateDate/actorId/contentId/isSeen/username/type`, `@JsonInclude(NON_NULL)`) | REST notifications; wire shape preserved | Clients |
| `controller/NotificationWebSocketController` (`@MessageMapping(NOTIFICATION_SEEN)` + `NOTIFICATION_SUBJECT`/`UNREAD_COUNT` pushes) | WS notifications | WS clients |

## 3. Internal / Encapsulated logic

| Type | Encapsulated behavior |
|---|---|
| `Notification` (`userId/actorId/contentId/isSeen/contentType/notificationType`), `NotificationType` (`FOLLOW_REQUEST,POST_REACTION,COMMENT,MENTION,COMMENT_REACTION,COMMENT_REPLY,REPOST`), `NotificationRepository` (`countByUserIdAndIsSeen`, paged by user/type) | Aggregate + persistence |
| `NotificationService` / `NotificationServiceImpl` (`handleSeen/processNotification/processByReaction/getAll/getByType/pendingCount`) | Shared exhaustive recipient resolution via ports, persistence + WS push |
| `ContentTarget` sealed interface (`PostTarget`, `CommentTarget`, `MessageTarget`, `UserTarget` records) + `ContentTarget.parse(String)` | Normalizes canonical URNs and legacy bare enum values (`POST`, `COMMENT`, `MESSAGE`, `USER`) once at the boundary; unknown/blank input throws `IllegalArgumentException` |
| `NotificationEventListener` | Event routing + email dispatch, idempotency guard, resolves recipient once per reaction/comment event and reuses it for persistence + WS push; message targets are explicitly rejected until chat-participant resolution exists |
| `NotificationType` (enum) | Label-only notification kind; not a sealed hierarchy |
| `NotificationMapper` | Entity → `NotificationResponse` via explicit record construction |
| `health/NotificationHealthIndicator` | Actuator health |

### Notification Targeting
- `ContentTarget.parse(contentUrn)` maps `urn:quietspace:post`, `urn:quietspace:comment`, `urn:quietspace:message`, and `urn:quietspace:user` to their sealed variants; legacy bare enums map to the same variants.
- Recipient resolution is an exhaustive switch over `ContentTarget`: post targets use `NotificationPostPort`, comment targets use `NotificationCommentPort`, user targets use the content id, and message targets require future chat-participant audience logic (currently rejected explicitly rather than misrouted to `COMMENT`).

## 4. Events consumed

`UserRegisteredEvent`, `PostCreatedEvent`, `CommentCreatedEvent`,
`ReactionAddedEvent`, `MessageSentEvent`, `UserFollowedEvent`
(`UserUnfollowedEvent` / `UserPrivacyChangedEvent` route to the post projector
instead). Delivery: transactional outbox → RabbitMQ `domain.events` →
`@EventListener`; at-least-once safe via `processed_events`.
