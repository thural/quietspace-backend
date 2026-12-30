# domain-post — Feed, Polls, Reposts, Visibility

**Gradle:** `:domain:domain-post` · **Package root:** `dev.thural.quietspace.domain.post`
**Dependencies:** `implementation(core-shared, core-data)`,
`implementation(domain-user, domain-photo, domain-reaction, domain-comment, domain-notification)`;
`testImplementation(core-security)`. Most coupled domain; all `implementation`
(non-transitive).

## 1. Responsibilities / Features

- Full post lifecycle: create (multipart with photo), get, put/patch, delete
  (cascades comments via `CommentCommandPort`), feed/search/byUser/commented/saved,
  save/unsave per user.
- Polls: `Poll` (dueDate + `PollOption[]`), one-vote-only `votePoll`.
- Reposts: `repostBy()` factory + `RepostRequest(text,postId)`.
- Privacy-aware feed: JPA `Specification`s (`visibleToUser` on denormalized tables,
  `containsText` via `UserQueryPort.searchUserIds`, `commentedByUser` via
  `CommentQueryPort.findPostIdsByUserId`), `PostSecurityService.canAccess` SpEL guard.
- Photo attachment delegation (persist/delete via photo domain).
- Event-driven visibility denormalization (ADR 005): `PostVisibilityProjector`
  maintains `PostAuthorVisibility(authorId→isPrivate)` + `ViewerAuthorAccess(viewerId,authorId)`
  from user follow/unfollow/privacy events, idempotent via `ProcessedEvent`.
- Enriched views: author, poll, photo, repost, like/dislike/comment counts, `userReaction`.

## 2. External API — consumed by other modules / app / clients

| Area | Type | Consumed as |
|---|---|---|
| `api/PostQueryPort` (`getPostSummary`, batch `getPostsSummary`) + `api/PostQueryAdapter` + `api/dto/PostSummaryDTO` record (`id/authorId/title/text/photoId`) | Public inbound read port | Cross-domain post reads |
| `adapter/PostCommentAdapter` | Implements comment-owned `CommentPostPort.postExists` | Called by `domain-comment` to validate `postId` |
| `adapter/PostNotificationAdapter` | Implements notification-owned `NotificationPostPort.findPostOwnerId` | Called by `domain-notification` (uses read-only `authorId` FK view) |
| `controller/PostController` (`/api/v1/posts`: feed/search/byUser/commented/saved/save/unsave/create/repost/get/put/delete/patch/vote-poll) + `dto/{PostRequest(PollRequest+MultipartFile photoData),PostResponse,PollRequest(dueDate+options),PollResponse(votedOption,voteCount,options),OptionResponse(label+voteShare),VoteRequest,RepostRequest}` | REST feed | Clients |
| `PostSecurityService` (bean name `postSecurity`) | `canAccess(postId,username)` method-security expression | `@PreAuthorize` in controllers |
| Published events | `PostCreatedEvent` | Consumed by `domain-notification` |

## 3. Internal / Encapsulated logic

| Type | Encapsulated behavior |
|---|---|
| `Post` (`title/text/photoId/authorId+User ManyToOne`, `Poll 1:1`, `votePoll()`, `repostBy()`), `Poll`, `PollOption` (`label+votes:List<UUID>`), `PostRepository` (`JpaRepository+JpaSpecificationExecutor`) | Aggregate + persistence (transitional dual mapping: legacy `user` association retained for feed-privacy joins; new code uses `authorId` FK) |
| `PostService` / `PostServiceImpl` | Author checks, photo persist/delete, comment-cascade, `PostCreatedEvent` publish |
| `PostMapper` | Entity → `PostResponse/PollResponse` with like/dislike/comment counts resolved via `User/Reaction/Comment` query ports; typed `ReactionType.LIKE`/`DISLIKE` filtering |
| `PostSpecifications` | `visibleToUser()`, `containsText()`, `commentedByUser()` specs |
| `PostVisibilityProjector` + `PostAuthorVisibility(+Repository)` + `ViewerAuthorAccess(+Repository)` | Denormalized read model + event projector |
| `health/PostHealthIndicator` | Actuator health |
