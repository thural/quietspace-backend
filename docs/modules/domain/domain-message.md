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
  (destinations from `core-messaging.WebSocketPaths`).
- Publishes `MessageSentEvent` (consumed by notification + chat last-message views).

## 2. External API — consumed by other modules / app / clients

| Area | Type | Consumed as |
|---|---|---|
| `controller/MessageController` (`/api/v1/messages`: create/delete/byChat/byId/unread/mark-read) + `dto/MessageRequest(chatId/sender/recipient/text/photo)`, `dto/MessageResponse(BaseResponse)` | REST messages | Clients |
| `controller/ChatWebSocketController` (STOMP: `PUBLIC/PRIVATE/DELETE/SEEN/LEAVE/TYPING/JOIN_CHAT`) | WS realtime | WS clients |
| `adapter/MessageChatAdapter` | Implements chat-owned `ChatMessagePort` (last-message + first-message delegation) | Called by `domain-chat.ChatServiceImpl`; the wire between the two domains |
| Published events | `MessageSentEvent` | Consumed by `domain-notification` and `domain-chat` |

## 3. Internal / Encapsulated logic

| Type | Encapsulated behavior |
|---|---|
| `Message` (`ManyToOne Chat`, `senderId/recipientId/text/photoId/isSeen`, `create()/markAsSeen()`), `MessageRepository` (`findAllByChatId` paged, last-message lookup) | Aggregate + persistence |
| `MessageService` / `MessageServiceImpl` | `add/delete/byChat/lastByChat/setSeen/byId/unreadCount`, validation, event publish |
| `MessageMapper` | Entity ↔ `MessageResponse` (sender/recipient names via `UserQueryPort`) |
| `health/MessageHealthIndicator` | Actuator health |
