package dev.thural.quietspace.domain.notification;

import dev.thural.quietspace.core.eventing.CommentCreatedEvent;
import dev.thural.quietspace.core.eventing.EventEnvelope;
import dev.thural.quietspace.core.eventing.MessageSentEvent;
import dev.thural.quietspace.core.eventing.PostCreatedEvent;
import dev.thural.quietspace.core.eventing.ProcessedEvent;
import dev.thural.quietspace.core.eventing.ProcessedEventRepository;
import dev.thural.quietspace.core.eventing.ReactionAddedEvent;
import dev.thural.quietspace.core.eventing.UserFollowedEvent;
import dev.thural.quietspace.core.eventing.UserRegisteredEvent;
import dev.thural.quietspace.domain.notification.port.NotificationCommentPort;
import dev.thural.quietspace.domain.notification.port.NotificationPostPort;
import dev.thural.quietspace.infra.mail.EmailEvent;
import dev.thural.quietspace.infra.mail.EmailEventPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static dev.thural.quietspace.core.messaging.constant.WebSocketPaths.NOTIFICATION_SUBJECT;
import static dev.thural.quietspace.core.messaging.constant.WebSocketPaths.UNREAD_COUNT;
import static dev.thural.quietspace.domain.notification.NotificationType.COMMENT_REACTION;
import static dev.thural.quietspace.domain.notification.NotificationType.POST_REACTION;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationEventListener {

    private static final String CONSUMER = "notification";

    private final NotificationRepository notificationRepository;
    private final NotificationMapper notificationMapper;
    private final NotificationCommentPort commentPort;
    private final NotificationPostPort postPort;
    private final SimpMessagingTemplate template;
    private final ProcessedEventRepository processedEventRepository;
    private final EmailEventPublisher emailEventPublisher;

    @Value("${spring.application.mailing.frontend.activation-url}")
    private String activationUrl;

    @EventListener
    @Transactional
    public void onUserRegistered(EventEnvelope envelope) {
        if (!(envelope.payload() instanceof UserRegisteredEvent event)) {
            return;
        }
        if (processedEventRepository.existsByEventIdAndConsumer(envelope.eventId(), CONSUMER)) {
            log.debug("Event {} already processed, skipping", envelope.eventId());
            return;
        }
        log.info("Processing UserRegisteredEvent for user {}", event.userId());
        // Send welcome notification
        var notification = notificationRepository.save(
                Notification.builder()
                        .notificationType(NotificationType.FOLLOW_REQUEST)
                        .contentId(event.userId())
                        .actorId(event.userId())
                        .userId(event.userId())
                        .build()
        );
        sendNotification(event.userId(), notification);
        sendActivationEmail(event);
        processedEventRepository.save(ProcessedEvent.builder()
                .eventId(envelope.eventId())
                .consumer(CONSUMER)
                .eventType(envelope.eventType())
                .processedAt(java.time.OffsetDateTime.now())
                .build());
    }

    private void sendActivationEmail(UserRegisteredEvent event) {
        Map<String, Object> variables = new HashMap<>();
        variables.put("username", event.username());
        variables.put("confirmationUrl", activationUrl);
        variables.put("activationCode", event.activationCode());

        emailEventPublisher.publish(new EmailEvent(
                event.email(),
                "account activation",
                "activate_account",
                variables
        ));
    }

    @EventListener
    @Transactional
    public void onPostCreated(EventEnvelope envelope) {
        if (!(envelope.payload() instanceof PostCreatedEvent)) {
            return;
        }
        if (processedEventRepository.existsByEventIdAndConsumer(envelope.eventId(), CONSUMER)) {
            log.debug("Event {} already processed, skipping", envelope.eventId());
            return;
        }
        log.info("Processing PostCreatedEvent for post {}", envelope.aggregateId());
        // Handle mentions, etc.
        processedEventRepository.save(ProcessedEvent.builder()
                .eventId(envelope.eventId())
                .consumer(CONSUMER)
                .eventType(envelope.eventType())
                .processedAt(java.time.OffsetDateTime.now())
                .build());
    }

    @EventListener
    @Transactional
    public void onCommentCreated(EventEnvelope envelope) {
        if (!(envelope.payload() instanceof CommentCreatedEvent event)) {
            return;
        }
        if (processedEventRepository.existsByEventIdAndConsumer(envelope.eventId(), CONSUMER)) {
            log.debug("Event {} already processed, skipping", envelope.eventId());
            return;
        }
        log.info("Processing CommentCreatedEvent for comment {}", event.commentId());
        var notification = notificationRepository.save(
                Notification.builder()
                        .notificationType(NotificationType.COMMENT)
                        .contentId(event.commentId())
                        .actorId(event.authorId())
                        .userId(getUserIdByPostId(event.postId()))
                        .build()
        );
        sendNotification(getUserIdByPostId(event.postId()), notification);
        processedEventRepository.save(ProcessedEvent.builder()
                .eventId(envelope.eventId())
                .consumer(CONSUMER)
                .eventType(envelope.eventType())
                .processedAt(java.time.OffsetDateTime.now())
                .build());
    }

    @EventListener
    @Transactional
    public void onReactionAdded(EventEnvelope envelope) {
        if (!(envelope.payload() instanceof ReactionAddedEvent event)) {
            return;
        }
        if (processedEventRepository.existsByEventIdAndConsumer(envelope.eventId(), CONSUMER)) {
            log.debug("Event {} already processed, skipping", envelope.eventId());
            return;
        }
        log.info("Processing ReactionAddedEvent for reaction {}", event.reactionId());
        NotificationType type = switch (normalizeContentType(event.contentType())) {
            case "urn:quietspace:comment" -> COMMENT_REACTION;
            case "urn:quietspace:post" -> POST_REACTION;
            default -> throw new IllegalArgumentException("Unknown content type: " + event.contentType());
        };
        var notification = notificationRepository.save(
                Notification.builder()
                        .notificationType(type)
                        .contentId(event.contentId())
                        .actorId(event.actorId())
                        .userId(getRecipientId(type, event.contentId()))
                        .build()
        );
        sendNotification(getRecipientId(toNotificationType(event.contentType()), event.contentId()), notification);
        processedEventRepository.save(ProcessedEvent.builder()
                .eventId(envelope.eventId())
                .consumer(CONSUMER)
                .eventType(envelope.eventType())
                .processedAt(java.time.OffsetDateTime.now())
                .build());
    }

    @EventListener
    @Transactional
    public void onMessageSent(EventEnvelope envelope) {
        if (!(envelope.payload() instanceof MessageSentEvent)) {
            return;
        }
        if (processedEventRepository.existsByEventIdAndConsumer(envelope.eventId(), CONSUMER)) {
            log.debug("Event {} already processed, skipping", envelope.eventId());
            return;
        }
        log.info("Processing MessageSentEvent for message {}", envelope.aggregateId());
        // Note: MessageSentEvent doesn't have recipientId, notification would need to be sent to chat participants
        processedEventRepository.save(ProcessedEvent.builder()
                .eventId(envelope.eventId())
                .consumer(CONSUMER)
                .eventType(envelope.eventType())
                .processedAt(java.time.OffsetDateTime.now())
                .build());
    }

    @EventListener
    @Transactional
    public void onUserFollowed(EventEnvelope envelope) {
        if (!(envelope.payload() instanceof UserFollowedEvent event)) {
            return;
        }
        if (processedEventRepository.existsByEventIdAndConsumer(envelope.eventId(), CONSUMER)) {
            log.debug("Event {} already processed, skipping", envelope.eventId());
            return;
        }
        log.info("Processing UserFollowedEvent for user {}", event.followedId());
        var notification = notificationRepository.save(
                Notification.builder()
                        .notificationType(NotificationType.FOLLOW_REQUEST)
                        .contentId(event.followedId())
                        .actorId(event.followerId())
                        .userId(event.followedId())
                        .build()
        );
        sendNotification(event.followedId(), notification);
        processedEventRepository.save(ProcessedEvent.builder()
                .eventId(envelope.eventId())
                .consumer(CONSUMER)
                .eventType(envelope.eventType())
                .processedAt(java.time.OffsetDateTime.now())
                .build());
    }

    private void sendNotification(UUID recipientId, Notification notification) {
        var response = notificationMapper.toResponse(notification);
        try {
            log.info("Notified {} user {}", response.getType(), response.getActorId());
            template.convertAndSendToUser(recipientId.toString(), NOTIFICATION_SUBJECT, response);
            int unreadCount = notificationRepository.countByUserIdAndIsSeen(recipientId, false);
            template.convertAndSendToUser(recipientId.toString(), UNREAD_COUNT, unreadCount);
        } catch (Exception e) {
            log.info("Failed to notify {} user {}", response.getType(), response.getActorId(), e);
        }
    }

    private NotificationType toNotificationType(String entityType) {
        return switch (normalizeContentType(entityType)) {
            case "urn:quietspace:post" -> NotificationType.POST_REACTION;
            case "urn:quietspace:comment" -> NotificationType.COMMENT_REACTION;
            case "urn:quietspace:message" -> NotificationType.COMMENT;
            case "urn:quietspace:user" -> NotificationType.FOLLOW_REQUEST;
            default -> throw new IllegalArgumentException("Unknown entity type: " + entityType);
        };
    }

    /**
     * Maps legacy bare enum payloads (e.g. {@code POST} from in-flight outbox
     * rows written before the URN migration) to canonical content URNs.
     */
    static String normalizeContentType(String contentType) {
        return switch (contentType) {
            case "POST" -> "urn:quietspace:post";
            case "COMMENT" -> "urn:quietspace:comment";
            case "MESSAGE" -> "urn:quietspace:message";
            case "USER" -> "urn:quietspace:user";
            default -> contentType;
        };
    }

    private UUID getRecipientId(NotificationType type, UUID contentId) {
        return switch (type) {
            case COMMENT, POST_REACTION -> getUserIdByPostId(contentId);
            case COMMENT_REPLY, COMMENT_REACTION -> getUserIdByCommentId(contentId);
            case FOLLOW_REQUEST -> contentId;
            default -> throw new RuntimeException("(!) implement mention feature");
        };
    }

    private UUID getUserIdByPostId(UUID postId) {
        return postPort.findPostOwnerId(postId);
    }

    private UUID getUserIdByCommentId(UUID commentId) {
        return commentPort.findCommentOwnerId(commentId);
    }
}
