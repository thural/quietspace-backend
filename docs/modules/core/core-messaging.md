# core-messaging — WebSocket (STOMP) + RabbitMQ Infrastructure

**Gradle:** `:core:core-messaging` · **Package root:** `dev.thural.quietspace.core.messaging`
**Dependencies:** `implementation(project(":core:core-shared"))`,
`implementation(project(":core:core-security"))`; starters
(webmvc/security/validation/data-jpa/rabbitmq/mail/websocket), `spring-security-messaging`,
`spring-messaging`, `jackson-databind`, `mapstruct`, `springwolf-stomp/ui/web:3.0.0`
(WebSocket API docs live with this infra).
**ArchUnit:** `CoreMessagingArchitectureRulesTest` — must NOT depend on `core.web`.

## 1. Responsibilities / Features

Real-time + async messaging backbone:

- RabbitMQ topology (`RabbitMQConfig`): `email.exchange/queue/binding` + DLX/DLQ,
  `domain.events` exchange/queue, `JacksonJsonMessageConverter`, `RabbitTemplate`.
- Outbox relay metrics: `OutboxEventPublisher` increments the
  `quietspace.outbox.events` Micrometer Counter (tag `eventType=...`) after each
  successful RabbitMQ publish; Prometheus exposes it as
  `quietspace_outbox_events_total` for throughput dashboards.
- Full STOMP-over-WebSocket stack (`config/WebSocketConfig`,
  `@EnableWebSocketMessageBroker`): broker prefixes (`/user`, `/public`, `/private`),
  app prefix `/app`, SockJS endpoints `/ws`, `/ws/raw`, JWT CONNECT interceptor,
  task executor with `SecurityContext` propagation.
- Message authorization (`config/WebSocketSecurityConfig`,
  `@EnableWebSocketSecurity`): permit `CONNECT/HEARTBEAT/UNSUBSCRIBE/DISCONNECT` +
  `/public/**`, authenticated for `/app/**`, `/user/**`, `/private/**`, `denyAll`
  fallback; no-op `csrfChannelInterceptor` replacing `XorCsrfChannelInterceptor`
  for stateless JWT.
- Handshake principal resolution via `core-shared` DIP `WebSocketUserPort`
  (decouples WS infra from `domain-user`).
- Presence tracking: `SocketEventListener` sets `ONLINE/OFFLINE` via user port and
  broadcasts typed `UserOnline`/`UserOffline` records to `/public` (legacy wire
  fields `type=CONNECT/DISCONNECT` and `message=username` retained).
- Sealed WebSocket protocol: inbound `ChatCommand` records (`SendMessage`,
  `DeleteMessage`, `MarkMessageSeen`, `JoinChat`, `LeaveChat`,
  `ChangeTypingStatus`) are separate from outbound `ChatServerEvent` records
  (`MessagePosted`, `MessageDeleted`, `MessageSeen`, `MemberJoined`,
  `MemberLeft`, `TypingChanged`, `CommandRejected`); immutable
  `NotificationEvent` record, `SystemEvent`, `EventType.SEEN_NOTIFICATION`,
  canonical destination constants (`WebSocketPaths`), STOMP docs via SpringWolf.

## 2. External API — consumed by other modules / app / clients

| Type | Consumed as |
|---|---|
| `RabbitMQConfig` beans (exchanges/queues/template/converter) | Auto-wired messaging topology for email + domain events |
| `config/WebSocketConfig`, `config/WebSocketSecurityConfig` (incl. `messageAuthorizationManager`, `csrfChannelInterceptor`) | Auto-wired STOMP endpoints, broker, auth rules |
| `constant/WebSocketPaths` (e.g. `PUBLIC_CHAT`, `PRIVATE_CHAT`, `CHAT_EVENT`, `JOIN/LEAVE/DELETE/SEEN/TYPING`, `SET_ONLINE_STATUS`, `ONLINE_USERS`, `NOTIFICATION_*`, `USER_PUBLIC`, `ERROR_EVENT`, `SYSTEM_EVENT`, `UNREAD_COUNT`) | Canonical destinations subscribed/sent by clients and `domain-chat/message/notification` controllers |
| `event/EventType` (`SEEN_NOTIFICATION`) | Retained enum discriminator for notification WS events; chat/presence use sealed records |
| `event/message/ChatCommand` sealed interface (`SendMessage(chatId/recipientId/text)`, `DeleteMessage(messageId)`, `MarkMessageSeen(messageId)`, `JoinChat(chatId/recipientId)`, `LeaveChat(chatId)`, `ChangeTypingStatus(chatId/isTyping)`) | Inbound WS command records; `ChatWebSocketController` derives `actorId` from the authenticated STOMP principal, never from client payload fields |
| `event/message/ChatServerEvent` sealed interface (`MessagePosted`, `MessageDeleted`, `MessageSeen`, `MemberJoined`, `MemberLeft`, `TypingChanged`, `CommandRejected(reason, originalPayload)`) | Outbound WS event records with stable `type` discriminator (`MESSAGE_POSTED`, `DELETE_MESSAGE`, `SEEN_MESSAGE`, `JOINED_CHAT`, `LEFT_CHAT`, `TYPING_CHANGED`, `EXCEPTION`); failures are explicit `CommandRejected` variants |
| `event/message/UserOnline`, `UserOffline` records | Typed presence broadcasts with `username`, legacy `message`, and `type=CONNECT/DISCONNECT` wire fields |
| `event/message/NotificationEvent` record (`notificationId/actorId/recipientId/type`), `SystemEvent` (`message/severity/type`) | Wire payloads for notification and diagnostic WS events |
| `model/UserRepresentation` (`username/firstname/lastname/statusType/email`) | WS-facing user DTO |
| `controller/SystemWebSocketController` (`@MessageMapping("/system/event") → @SendTo("/system/event")`, `@PreAuthorize("isAuthenticated()")`) | Diagnostic echo endpoint |
| `event/listener/SocketEventListener` side effects | Observable `/public` `UserOnline`/`UserOffline` presence broadcasts |

## 3. Internal / Encapsulated logic

| Type | Encapsulated behavior |
|---|---|
| `config/StompPrincipal implements Principal` (package-private) | `name=userId` holder; never imported outside |
| `config/CustomHandshakeHandler extends DefaultHandshakeHandler` (package-private `@Component`) | `determineUser` JWT→UUID mapping via `WebSocketUserPort.currentUserId()` |
| `config/CustomHandshakeInterceptor` | Copies `SecurityContext` into handshake `attributes["SPRING_SECURITY_CONTEXT"]` |
| `WebSocketConfig#configureClientInboundChannel` internals | Private `handleConnect` (Bearer → `UserDetails` → `userIdForUsername` → STOMP principal) and `restoreSecurityContext` (principal → `userForId` → `SecurityContext`); custom `ThreadPoolTaskExecutor("ws-inbound-")` with context-snapshot decorator |
| `WebSocketSecurityConfig#csrfChannelInterceptor` rationale | Inline-documented JWT-stateless vs cookie-CSRF tradeoff |

## 4. Consumers

- `domain-chat`, `domain-message` (`ChatWebSocketController`), `domain-notification`
  (`NotificationWebSocketController`), `domain-user` (`UserWebSocketController`)
  send/receive on the destinations above.
- `core-shared EmailEventPublisher/Consumer` use the RabbitMQ topology.
- Depends toward `core-shared` (events, ports, utils) and `core-security`
  (`JwtTokenService`); never toward `core-web` or domains.
