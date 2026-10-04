# domain-comment — Threaded Comments

**Gradle:** `:domain:domain-comment` · **Package root:** `dev.thural.quietspace.domain.comment`
**Dependencies:** `implementation(core-shared, core-data, domain-user, domain-reaction, domain-notification)`;
`testImplementation(domain-post, core-security)` (post only as repository-test fixture).

## 1. Responsibilities / Features

- Post-scoped CRUD + nested replies (`parentId`): byPost/byUser/replies/latest,
  create/update/delete/patch.
- Per-user/post queries, counts (`countCommentsByPostId`) and post-id sets
  (`findPostIdsByUserId`) backing `domain-post` feed specs and `PostMapper`.
- Referential integrity: validates `postId` via `CommentPostPort.postExists`
  (implemented by `domain-post`); explicit cascade hook `deleteAllByPostId`
  invoked on post delete (replaces removed `Post.comments` collection).
- Notification fan-out via `CommentCreatedEvent`; reaction counts and author
  display resolved via `ReactionQueryPort` / `UserQueryPort` (never foreign repos).

## 2. External API — consumed by other modules / app / clients

| Area | Type | Consumed as |
|---|---|---|
| `api/CommentQueryPort` (`getCommentSummary(s)`, `countCommentsByPostId`, `findPostIdsByUserId`) + `api/CommentQueryAdapter` + `api/dto/CommentSummaryDTO(id,postId,authorId,parentId,text)` | Public inbound query port | Called by `domain-post` (`PostMapper`, `PostSpecifications.commentedByUser`) |
| `api/CommentCommandPort` (`deleteAllByPostId`) + `api/CommentCommandAdapter` (`@Transactional` bulk delete) | Public inbound command port | Called by `domain-post` on post delete |
| `port/CommentPostPort` (`postExists`) — consumer-owned, implemented by `domain-post.PostCommentAdapter` | Driven port (this module owns, another implements) | Called by `CommentServiceImpl` before create |
| `adapter/CommentNotificationAdapter` | Implements notification-owned `NotificationCommentPort.findCommentOwnerId` (uses `Comment.userId` FK column) | Called by `domain-notification` |
| `controller/CommentController` (`/api/v1/comments`: byPost/byUser/latest/replies/get/create/put/delete/patch) + `dto/CommentRequest(postId/parentId/text)`, `dto/CommentResponse` (author/photo/reaction enrichments) | REST comments | Clients |
| Published events | `CommentCreatedEvent` | Consumed by `domain-notification` |

## 3. Internal / Encapsulated logic

| Type | Encapsulated behavior |
|---|---|
| `Comment` (`parentId`, `text`, plain-UUID `userId`/`postId`, no joins), `CommentRepository` (`findAllByPostId`, `findDistinctPostIdsByUserId`, `deleteAllByPostId`) | Aggregate + persistence |
| `CommentService` / `CommentServiceImpl` | Validation via port, `CommentCreatedEvent` publish |
| `CommentMapper` | Entity ↔ `CommentResponse/Request` + reaction counts/usernames via query ports |
| `health/CommentHealthIndicator` | Actuator health |
