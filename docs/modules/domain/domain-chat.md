# domain-chat — Conversations / Membership

**Gradle:** `:domain:domain-chat` · **Package root:** `dev.thural.quietspace.domain.chat`
**Dependencies:** `implementation(core-shared, core-data, domain-user)`,
`spring-boot-starter-websocket`, `spring-messaging`; `testImplementation(core-security)`.

## 1. Responsibilities / Features

- Direct + group chats: create (bootstraps first message via `ChatMessagePort`),
  `getByUser/getById`, update (rename), delete, `addMember/removeMember` with
  membership auth.
- Inbox lists enriched with recent-message preview (resolved through the driven
  port so chat never depends on message).
- Ephemeral typing payloads (`TypingStatus`). Exposes **no `api/` query port** —
  the direction is inverted: `domain-message` pulls chat / implements chat's port.

## 2. External API — consumed by other modules / app / clients

| Area | Type | Consumed as |
|---|---|---|
| `port/ChatMessagePort` (`findLastMessage`, `postFirstMessage`) — consumer-owned, implemented by `domain-message.MessageChatAdapter` | Driven port (this module owns, another implements) | Called by `ChatServiceImpl` for creation bootstrap + last-message enrichment |
| `dto/ChatMessageView` (`id/chatId/sender/recipient/text/isSeen/photoId`) | Chat-owned message view (avoids dep on message) | Populated via port, returned inside `ChatResponse` |
| `controller/ChatController` (`/api/v1/chats`: list/byId/byMember/create/patch/addMember/removeMember/delete) + `dto/{ChatResponse record(id/version/createDate/updateDate/userIds/members/recentMessage; defensive immutable copies of list fields),CreateChatRequest(isGroupChat/recipientId/text/userIds),UpdateChatRequest(name),TypingStatus(chatId/userId/isTyping)}` | REST chats; wire shape preserved | Clients |

## 3. Internal / Encapsulated logic

| Type | Encapsulated behavior |
|---|---|
| `Chat` (`name + ManyToMany User users`, `addMember/removeMember`), `ChatRepository` (CRUD + membership queries) | Aggregate + persistence (legacy join retained; new cross-aggregate links use UUID FKs elsewhere) |
| `ChatService` / `ChatServiceImpl` | Membership auth, first-message delegation, last-message enrichment |
| `ChatMapper` | `Chat → ChatResponse` via explicit record construction with members + `ChatMessageView` |
| `health/ChatHealthIndicator` | Actuator health |
