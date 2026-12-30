# Domain Event Catalog

## Overview
All domain events are defined in `core-eventing` and published via the
**Transactional Outbox** pattern for guaranteed at-least-once delivery.

Domain events are immutable facts: `DomainEvent` is a closed sealed interface and
each event is a record carrying only its payload fields. Delivery metadata lives
in a separate `EventEnvelope` record, so aggregate identity is supplied at
publication time instead of mutating event instances.

```java
public sealed interface DomainEvent
        permits UserRegisteredEvent, UserDeletedEvent, UserFollowedEvent,
                UserUnfollowedEvent, UserPrivacyChangedEvent, PostCreatedEvent,
                CommentCreatedEvent, MessageSentEvent, ReactionAddedEvent {
}

public record UserRegisteredEvent(
        UUID userId, String username, String email, String activationCode
) implements DomainEvent {}

public record EventEnvelope(
        UUID eventId,
        OffsetDateTime occurredAt,
        String aggregateType,
        UUID aggregateId,
        String eventType,
        DomainEvent payload
) {}
```

---

## Wire Format and Compatibility

`EventSerializer` reads and writes the **flat JSON shape** used by existing
outbox rows and RabbitMQ messages: envelope metadata and payload fields share
one top-level JSON object.

```json
{
  "eventId": "00000000-0000-0000-0000-000000000000",
  "timestamp": "2026-01-01T00:00:00Z",
  "aggregateType": "User",
  "aggregateId": "00000000-0000-0000-0000-000000000000",
  "eventType": "UserPrivacyChanged",
  "userId": "00000000-0000-0000-0000-000000000000",
  "private": true
}
```

- Legacy outbox rows and broker payloads remain decodable.
- Decoding strips envelope fields (`eventId`, `timestamp`, `aggregateType`,
  `aggregateId`, `eventType`) and dispatches over the concrete event records to
  build the typed payload.
- Unknown or missing `eventType` is rejected with `IllegalArgumentException`.
  `DomainEventConsumer` converts deserialization failures into
  `AmqpRejectAndDontRequeueException` (dead-letter path, no requeue).
- `timestamp` is the wire name for `EventEnvelope.occurredAt`.
- `UserPrivacyChangedEvent.isPrivate` keeps its legacy wire name `"private"`.
- No Jackson polymorphic default typing is enabled.

### Notification ContentTarget
`domain-notification` normalizes content references once at the listener/controller boundary via `ContentTarget.parse(String)`:

| Accepted input | Variant |
|---|---|
| `urn:quietspace:post` or legacy `POST` | `PostTarget` |
| `urn:quietspace:comment` or legacy `COMMENT` | `CommentTarget` |
| `urn:quietspace:message` or legacy `MESSAGE` | `MessageTarget` |
| `urn:quietspace:user` or legacy `USER` | `UserTarget` |

Unknown or blank input throws `IllegalArgumentException`. Recipient resolution is
an exhaustive switch over `ContentTarget`: post/comment owners resolve through
query ports, user targets use the content id, and `MessageTarget` is rejected
explicitly until chat-participant audience resolution exists (never misrouted as
`COMMENT`).

---

## Envelope Metadata

Every event envelope carries:

| Property | Type | Description |
|----------|------|-------------|
| `eventId` | UUID | Unique event identifier (idempotency key) |
| `occurredAt` | OffsetDateTime | Event creation time (wire field `timestamp`) |
| `aggregateType` | String | Aggregate type, e.g. `"User"` |
| `aggregateId` | UUID | Aggregate identifier used for routing |
| `eventType` | String | Stable event type discriminator |
| `payload` | DomainEvent | Immutable event record |

`TransactionalEventPublisher.publish(aggregateType, aggregateId, payload)`
assigns the envelope metadata and writes the serialized flat payload to the
outbox in the caller's transaction.

---

## Events

Event tables below list payload fields; envelope metadata is common to all
events.

### 1. UserRegisteredEvent
| Property | Type | Description |
|----------|------|-------------|
| `userId` | UUID | Registered user ID |
| `username` | String | Registered username |
| `email` | String | Registered email |
| `activationCode` | String | Account activation code (for activation email) |

**Aggregate**: `User` / user ID
**Event type**: `UserRegistered`
**Publisher**: `domain-user` → `AuthService.register()`, `resendActivationToken()` (via `TransactionalEventPublisher`, same TX as user + token persist)
**Consumers**: `domain-notification` → welcome notification + activation email (`EmailEvent` → `email.queue`); `domain-post` → `PostVisibilityProjector` (default visibility row)
**Routing Key**: `domain.user.registered`

---

### 2. UserDeletedEvent
| Property | Type | Description |
|----------|------|-------------|
| `userId` | UUID | Deleted user ID |

**Aggregate**: `User` / user ID
**Event type**: `UserDeleted`
**Publisher**: `domain-user` → `UserServiceImpl.deleteUserById()`
**Consumers**: `domain-photo` → `PhotoCleanupListener` (deletes orphaned photos)
**Routing Key**: `domain.user.deleted`

---

### 3. PostCreatedEvent
| Property | Type | Description |
|----------|------|-------------|
| `postId` | UUID | Created post ID |
| `authorId` | UUID | Post author ID |
| `title` | String | Post title |
| `text` | String | Post content |

**Aggregate**: `Post` / post ID
**Event type**: `PostCreated`
**Publisher**: `domain-post` → `PostService.createPost()`
**Consumers**: `domain-notification` → mention notifications
**Routing Key**: `domain.post.created`

---

### 4. CommentCreatedEvent
| Property | Type | Description |
|----------|------|-------------|
| `commentId` | UUID | Created comment ID |
| `postId` | UUID | Parent post ID |
| `authorId` | UUID | Comment author ID |
| `text` | String | Comment content |

**Aggregate**: `Comment` / comment ID
**Event type**: `CommentCreated`
**Publisher**: `domain-comment` → `CommentService.createComment()`
**Consumers**: `domain-notification` → comment notification to post owner
**Routing Key**: `domain.comment.created`

---

### 5. ReactionAddedEvent
| Property | Type | Description |
|----------|------|-------------|
| `reactionId` | UUID | Created reaction ID |
| `contentId` | UUID | Target content ID (post/comment/message) |
| `contentType` | String | Canonical target URN (`urn:quietspace:post`, etc.; legacy enum values accepted) |
| `reactionType` | ReactionType | Typed reaction kind (`LIKE`, `DISLIKE`); serialized with legacy lowercase wire values (`like`, `dislike`) |
| `actorId` | UUID | User who added reaction |

**Aggregate**: `Reaction` / reaction ID
**Event type**: `ReactionAdded`
**Publisher**: `domain-reaction` → `ReactionService.addReaction()`
**Consumers**: `domain-notification` → parses `contentType` once into sealed `ContentTarget` (`PostTarget`/`CommentTarget`; message/user targets rejected explicitly), resolves the content owner once, then persists and pushes the notification
**Routing Key**: `domain.reaction.added`

---

### 6. MessageSentEvent
| Property | Type | Description |
|----------|------|-------------|
| `messageId` | UUID | Sent message ID |
| `chatId` | UUID | Chat ID |
| `senderId` | UUID | Message sender ID |
| `text` | String | Message content |

**Aggregate**: `Message` / message ID
**Event type**: `MessageSent`
**Publisher**: `domain-message` → `MessageService.sendMessage()`
**Consumers**: `domain-notification` → message notification; `domain-chat` → update last message
**Routing Key**: `domain.message.sent`

---

### 7. UserFollowedEvent
| Property | Type | Description |
|----------|------|-------------|
| `followerId` | UUID | User who followed |
| `followedId` | UUID | User who was followed |

**Aggregate**: `User` / followed user ID
**Event type**: `UserFollowed`
**Publisher**: `domain-user` → `UserService.followUser()`, `acceptFollowRequest()` / `rejectFollowRequest()`
**Consumers**: `domain-notification` → follow notification; `domain-post` → `PostVisibilityProjector`
**Routing Key**: `domain.user.followed`

---

### 8. UserUnfollowedEvent
| Property | Type | Description |
|----------|------|-------------|
| `followerId` | UUID | User who unfollowed |
| `followedId` | UUID | User who was unfollowed |

**Aggregate**: `User` / unfollowed user ID
**Event type**: `UserUnfollowed`
**Publisher**: `domain-user` → `UserService.unfollowUser()`, `removeFollower()`
**Consumers**: `domain-post` → `PostVisibilityProjector` (removes viewer→author access edge)
**Routing Key**: `domain.user.unfollowed`

---

### 9. UserPrivacyChangedEvent
| Property | Type | Description |
|----------|------|-------------|
| `userId` | UUID | User ID |
| `isPrivate` | boolean | New privacy state (wire field `"private"`) |

**Aggregate**: `User` / user ID
**Event type**: `UserPrivacyChanged`
**Publisher**: `domain-user` → `UserService.saveProfileSettings()` (only on change)
**Consumers**: `domain-post` → `PostVisibilityProjector` (upserts author visibility row)
**Routing Key**: `domain.user.privacy-changed`
**Consistency note**: see ADR 005 — sub-second propagation window accepted by product sign-off.

---

### 10. EmailEvent
`EmailEvent` is an email-delivery payload, not a member of the sealed
`DomainEvent` hierarchy.

| Property | Type | Description |
|----------|------|-------------|
| `to` | String | Recipient email |
| `subject` | String | Email subject |
| `templateName` | String | Thymeleaf template name |
| `variables` | Map<String, Object> | Template variables |

**Publisher**: Any domain via `EmailEventPublisher`
**Consumer**: `core-messaging` → `EmailEventConsumer` → `EmailService`
**Queue**: `email.queue` (bound to `email.exchange`)

---

## Infrastructure

### Transactional Outbox
| Component | Purpose |
|-----------|---------|
| `EventEnvelope` | Immutable record carrying event metadata plus `DomainEvent` payload |
| `OutboxEvent` | JPA entity: id, aggregateType, aggregateId, eventType, payload, createdAt, publishedAt |
| `OutboxEventRepository` | Spring Data: `findUnpublishedEvents()`, `markAsPublished()` |
| `TransactionalEventPublisher` | Builds an `EventEnvelope` and saves the flat payload to the outbox in the same transaction as the aggregate |
| `OutboxEventPoller` | `@Scheduled` (5s) polls unpublished, publishes to RabbitMQ, marks published |
| `OutboxEventPublisher` | Sends persisted JSON as raw AMQP message (unwraps double-encoded JSON) |

### RabbitMQ Topology
```
Exchange: domain.events (topic)
  └── Queues (per consumer domain):
      ├── notification.events (domain-notification)
      └── websocket.events (core-messaging STOMP relay)

Exchange: email.exchange (topic)
  └── Queue: email.queue (core-messaging EmailEventConsumer)
```

`DomainEventConsumer` deserializes the flat payload into an `EventEnvelope` and
dispatches it via `ApplicationEventPublisher`. Malformed JSON or unknown event
types are rejected without requeue.

### STOMP over WebSocket
- **Broker Relay**: RabbitMQ (`/topic`, `/queue`)
- **User Destination Prefix**: `/user`
- **Heartbeat**: 30s
- **Message Flow**: Domain event → RabbitMQ → STOMP relay → user's connected node → WebSocket session

#### Sealed chat protocol
- **Inbound `ChatCommand` (sealed records)**: `SendMessage(chatId, recipientId, text)`,
  `DeleteMessage(messageId)`, `MarkMessageSeen(messageId)`,
  `JoinChat(chatId, recipientId)`, `LeaveChat(chatId)`,
  `ChangeTypingStatus(chatId, isTyping)`. `ChatWebSocketController` derives the
  acting `actorId` from the authenticated STOMP principal; client-supplied actor
  fields in legacy payloads are ignored.
- **Outbound `ChatServerEvent` (sealed records)**: `MessagePosted` (`MESSAGE_POSTED`),
  `MessageDeleted` (`DELETE_MESSAGE`), `MessageSeen` (`SEEN_MESSAGE`),
  `MemberJoined` (`JOINED_CHAT`), `MemberLeft` (`LEFT_CHAT`),
  `TypingChanged` (`TYPING_CHANGED`), and `CommandRejected` (`EXCEPTION`, carrying
  `reason` and optional original command). Failures never mutate a previously
  built event.
- **Destinations**: `ChatServerEventDispatcher` maps `MessagePosted`, `MemberJoined`,
  `MemberLeft` to `/public/chat`; `MessageDeleted`, `MessageSeen`, `TypingChanged`
  to `/private/chat/event`; `CommandRejected` to the destination of its original
  command (or `/_error` when absent).
- **Presence**: `SocketEventListener` broadcasts typed `UserOnline(username)` /
  `UserOffline(username)` records to `/public` (wire `type=CONNECT/DISCONNECT`,
  legacy `message=username` retained). `EventType` is reduced to
  `SEEN_NOTIFICATION` for `NotificationEvent`.

---

## Idempotency Contract
**All consumers MUST be idempotent** (at-least-once delivery).

```java
@EventListener
public void onUserRegistered(EventEnvelope envelope) {
    if (!(envelope.payload() instanceof UserRegisteredEvent event)) {
        return;
    }
    if (processedEventRepository.existsByEventIdAndConsumer(envelope.eventId(), "consumer-name")) {
        return; // Already processed
    }
    // ... process event
    processedEventRepository.save(ProcessedEvent.builder()
            .eventId(envelope.eventId())
            .consumer("consumer-name")
            .eventType(envelope.eventType())
            .processedAt(OffsetDateTime.now())
            .build());
}
```

**ProcessedEvent Table**: composite key (`eventId`, `consumer`), `processedAt`, TTL-based cleanup.

---

## Testing Events
| Test | Module | Purpose |
|------|--------|---------|
| `EventEnvelopeTest` | core-eventing | Envelope factory assigns metadata and validates required fields |
| `EventSerializerTest` | core-eventing | Serialize/deserialize roundtrip for every event variant plus legacy flat payload |
| `TransactionalEventPublisherTest` | core-eventing | Envelope written to outbox in same TX, aggregate metadata supplied at publish |
| per-event `*EventTest` | core-eventing | Record accessors and value equality for each event |
| `DomainEventConsumerTest` | core-messaging | Dispatch envelope; malformed/unknown payload rejected without requeue |
| `NotificationEventListenerTest` | domain-notification | Each `@EventListener` creates correct notification |
| `OutboxEventPollerIntegrationTest` | app | End-to-end: aggregate change → outbox → RabbitMQ → consumer |
