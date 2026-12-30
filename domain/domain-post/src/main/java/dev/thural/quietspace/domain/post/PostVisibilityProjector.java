package dev.thural.quietspace.domain.post;

import dev.thural.quietspace.core.eventing.EventEnvelope;
import dev.thural.quietspace.core.eventing.ProcessedEvent;
import dev.thural.quietspace.core.eventing.ProcessedEventRepository;
import dev.thural.quietspace.core.eventing.UserFollowedEvent;
import dev.thural.quietspace.core.eventing.UserPrivacyChangedEvent;
import dev.thural.quietspace.core.eventing.UserRegisteredEvent;
import dev.thural.quietspace.core.eventing.UserUnfollowedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Maintains the feed-visibility read model ({@code post_author_visibility},
 * {@code viewer_author_access}) from user lifecycle events (see ADR 005).
 *
 * <p>Idempotent via {@code processed_events}: at-least-once delivery is safe.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PostVisibilityProjector {

    private static final String CONSUMER = "post-visibility";

    private final PostAuthorVisibilityRepository visibilityRepository;
    private final ViewerAuthorAccessRepository accessRepository;
    private final ProcessedEventRepository processedEventRepository;

    @EventListener
    @Transactional
    public void onUserRegistered(EventEnvelope envelope) {
        if (!(envelope.payload() instanceof UserRegisteredEvent event)) {
            return;
        }
        if (alreadyProcessed(envelope.eventId())) {
            return;
        }
        UUID userId = event.userId();
        visibilityRepository.findById(userId)
                .orElseGet(() -> visibilityRepository.save(PostAuthorVisibility.builder()
                        .authorId(userId)
                        .isPrivate(false)
                        .build()));
        markProcessed(envelope.eventId(), envelope.eventType());
    }

    @EventListener
    @Transactional
    public void onUserPrivacyChanged(EventEnvelope envelope) {
        if (!(envelope.payload() instanceof UserPrivacyChangedEvent event)) {
            return;
        }
        if (alreadyProcessed(envelope.eventId())) {
            return;
        }
        PostAuthorVisibility visibility = visibilityRepository.findById(event.userId())
                .orElse(PostAuthorVisibility.builder().authorId(event.userId()).build());
        visibility.setIsPrivate(event.isPrivate());
        visibilityRepository.save(visibility);
        markProcessed(envelope.eventId(), envelope.eventType());
    }

    @EventListener
    @Transactional
    public void onUserFollowed(EventEnvelope envelope) {
        if (!(envelope.payload() instanceof UserFollowedEvent event)) {
            return;
        }
        if (alreadyProcessed(envelope.eventId())) {
            return;
        }
        if (!accessRepository.existsByViewerIdAndAuthorId(event.followerId(), event.followedId())) {
            accessRepository.save(ViewerAuthorAccess.builder()
                    .viewerId(event.followerId())
                    .authorId(event.followedId())
                    .build());
        }
        markProcessed(envelope.eventId(), envelope.eventType());
    }

    @EventListener
    @Transactional
    public void onUserUnfollowed(EventEnvelope envelope) {
        if (!(envelope.payload() instanceof UserUnfollowedEvent event)) {
            return;
        }
        if (alreadyProcessed(envelope.eventId())) {
            return;
        }
        accessRepository.deleteByViewerIdAndAuthorId(event.followerId(), event.followedId());
        markProcessed(envelope.eventId(), envelope.eventType());
    }

    private boolean alreadyProcessed(UUID eventId) {
        if (processedEventRepository.existsByEventIdAndConsumer(eventId, CONSUMER)) {
            log.debug("Event {} already processed, skipping", eventId);
            return true;
        }
        return false;
    }

    private void markProcessed(UUID eventId, String eventType) {
        processedEventRepository.save(ProcessedEvent.builder()
                .eventId(eventId)
                .consumer(CONSUMER)
                .eventType(eventType)
                .processedAt(OffsetDateTime.now())
                .build());
    }
}
