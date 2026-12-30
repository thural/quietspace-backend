# domain-reaction — Likes / Dislikes on Any Content

**Gradle:** `:domain:domain-reaction` · **Package root:** `dev.thural.quietspace.domain.reaction`
**Dependencies:** `implementation(core-shared, core-data, domain-user, domain-notification)`;
`testImplementation(domain-post, core-security)`.

## 1. Responsibilities / Features

Polymorphic engagement on any content addressed by a generic content URN
(e.g. `urn:quietspace:post`, `urn:quietspace:comment`, `urn:quietspace:message`)
and a typed `ReactionType` enum (`LIKE`, `DISLIKE`, defined in `core-shared`):

- Idempotent toggle (`handleReaction`/toggle), add/remove, `getUserReaction`,
  `countBy`, paged listings by content/type/user.
- Counts feed `PostMapper` / `CommentMapper` enrichment
  (`countByContentIdAndReactionType` → exposed as `countReactions` with a typed
  `ReactionType`, no hardcoded `"like"`).
- Emits `ReactionAddedEvent` (typed `ReactionType` payload) for notifications.
  Pure provider + event source — owns no driven `port/` and no `adapter/`
  (nothing to invert).
- Persists reaction kinds under legacy lowercase DB values via
  `ReactionTypeConverter`; JSON wire values remain `like`/`dislike` via
  `@JsonValue`/`@JsonCreator` on `ReactionType`.

## 2. External API — consumed by other modules / app / clients

| Area | Type | Consumed as |
|---|---|---|
| `api/ReactionQueryPort` (`getReactionSummary(s)`, `countReactions(contentId, ReactionType)`) + `api/ReactionQueryAdapter` + `api/dto/ReactionSummaryDTO(id,userId,username,contentId,contentType,reactionType)` | Public inbound read port; `ReactionSummaryDTO.reactionType` stays a lowercase wire string | Called by post/comment mappers for counts |
| `controller/ReactionController` (`/api/v1/reactions`: byUser/byContent/create/delete/toggle/byPost/count) + `dto/ReactionRequest(contentId/contentType/reactionType: ReactionType)`, `dto/ReactionResponse` | REST reactions; count endpoint parses `type` via `ReactionType.from` and rejects unknown values with 400 | Clients |
| Published events | `ReactionAddedEvent` (`ReactionType` field) | Consumed by `domain-notification` |

## 3. Internal / Encapsulated logic

| Type | Encapsulated behavior |
|---|---|
| `Reaction` (`userId/username/contentId/contentType/reactionType: ReactionType` + validated `create()` factory), `ReactionRepository` (counts + paged finders by content/user/type), `ReactionTypeConverter` (JPA lowercase string conversion) | Aggregate + persistence; existing DB rows remain readable |
| `ReactionService` / `ReactionServiceImpl` | Toggle semantics, typed filtering/counting, event publish |
| `ReactionMapper` | Entity ↔ `ReactionResponse`; exposes legacy lowercase reaction string on the wire |
| `health/ReactionHealthIndicator` | Actuator health |
