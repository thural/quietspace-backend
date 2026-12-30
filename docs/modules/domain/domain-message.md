# domain-message — Chat Messages + Realtime

**Gradle:** `:domain:domain-message` · **Package root:** `dev.thural.quietspace.domain.message`
**Dependencies:** `implementation(core-shared, core-data, core-messaging, domain-user, domain-chat, domain-photo)`,
`spring-boot-starter-websocket`, `spring-messaging`; `testImplementation(core-security)`.
One-way `message → chat` edge.

## 1. Responsibilities / Features

- Message CRUD with photo attachments: create (multipart), delete, byChat (paged
  history), byId; membership/photo validation.
- Read receipts (`isSeen`, `markAsRead`/`setSeen`), unread counts (`unreadCount`).
- Realtime delivery: STOMP fan-out for public/private/delete/seen/leave/typing/join
  (destinations from `core-messaging.WebSocketPaths`). Inbound payloads are sealed
  `ChatCommand` records; outbound payloads are sealed `ChatServerEvent` records
  routed by `ChatServerEventDispatcher`.
- Publishes `MessageSentEvent` (consumed by notification + chat last-message views).

## 2. External API — consumed by other modules / app / clients

| Area | Type | Consumed as |
|---|---|---|
| `controller/MessageController` (`/api/v1/messages`: create/delete/byChat/byId/unread/mark-read) + `dto/MessageRequest(chatId/sender/recipient/text/photo)`, `dto/MessageResponse` record (`id/version/createDate/updateDate/chatId/text/photo/isSeen/senderId/recipientId/senderName`, `@JsonInclude(NON_NULL)`) | REST messages; JSON shape preserved | Clients |
| `controller/ChatWebSocketController` (STOMP: `PUBLIC/PRIVATE/DELETE/SEEN/LEAVE/TYPING/JOIN_CHAT`) | Accepts `ChatCommand` records, derives actor identity from the STOMP `Principal`, returns `ChatServerEvent`; failures return `CommandRejected(reason, originalPayload)` | WS clients |
| `adapter/ChatServerEventDispatcher` | Exhaustive switch from each `ChatServerEvent` variant to its STOMP destination (`/public/chat`, `/private/chat/event`, or `/_error` for rejection without payload) | Called by `ChatWebSocketController` |
| `adapter/MessageChatAdapter` | Implements chat-owned `ChatMessagePort` (last-message + first-message delegation) | Called by `domain-chat.ChatServiceImpl`; the wire between the two domains |
| Published events | `MessageSentEvent` | Consumed by `domain-notification` and `domain-chat` |

## 3. Internal / Encapsulated logic

| Type | Encapsulated behavior |
|---|---|
| `Message` (`ManyToOne Chat`, `senderId/recipientId/text/photoId/isSeen`, `create()/markAsSeen()`), `MessageRepository` (`findAllByChatId` paged, last-message lookup) | Aggregate + persistence |
| `MessageService` / `MessageServiceImpl` | `add/delete/byChat/lastByChat/setSeen/byId/unreadCount`, validation, event publish |
| `MessageMapper` | Entity ↔ `MessageResponse` via explicit record construction (sender/recipient names via `UserQueryPort`) |
| Legacy command decoding | Existing `MessageRequest`-shaped JSON (extra `senderId`/`actorId` fields) still binds to `SendMessage`/`LeaveChat`/`JoinChat`; legacy `TypingStatus` JSON binds to `ChangeTypingStatus`; client-supplied actor ids are ignored |
| `health/MessageHealthIndicator` | Actuator health |
