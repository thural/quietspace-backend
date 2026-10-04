# domain-reaction — Likes / Dislikes on Any Content

**Gradle:** `:domain:domain-reaction` · **Package root:** `dev.thural.quietspace.domain.reaction`
**Dependencies:** `implementation(core-shared, core-data, domain-user, domain-notification)`;
`testImplementation(domain-post, core-security)`.

## 1. Responsibilities / Features

Polymorphic engagement on any content (`EntityType`: `POST/COMMENT/MESSAGE`
via `core-shared`; `ReactionType`: `LIKE/DISLIKE`):

- Idempotent toggle (`handleReaction`/toggle), add/remove, `getUserReaction`,
  `countBy`, paged listings by content/type/user.
- Counts feed `PostMapper` / `CommentMapper` enrichment
  (`countByContentIdAndReactionType` → exposed as `countReactions`).
- Emits `ReactionAddedEvent` for notifications. Pure provider + event source —
  owns no driven `port/` and no `adapter/` (nothing to invert).

## 2. External API — consumed by other modules / app / clients

| Area | Type | Consumed as |
|---|---|---|
| `api/ReactionQueryPort` (`getReactionSummary(s)`, `countReactions(contentId,type)`) + `api/ReactionQueryAdapter` + `api/dto/ReactionSummaryDTO(id,userId,username,contentId,contentType,reactionType)` | Public inbound read port | Called by post/comment mappers for counts |
| `controller/ReactionController` (`/api/v1/reactions`: byUser/byContent/create/delete/toggle/byPost/count) + `dto/ReactionRequest(contentId/contentType/reactionType)`, `dto/ReactionResponse` | REST reactions | Clients |
| Published events | `ReactionAddedEvent` | Consumed by `domain-notification` |

## 3. Internal / Encapsulated logic

| Type | Encapsulated behavior |
|---|---|
| `Reaction` (`userId/username/contentId/contentType/reactionType` + validated `create()` factory), `ReactionRepository` (counts + paged finders by content/user) | Aggregate + persistence |
| `ReactionService` / `ReactionServiceImpl` | Toggle semantics, event publish |
| `ReactionMapper` | Entity ↔ `ReactionResponse` |
| `health/ReactionHealthIndicator` | Actuator health |
