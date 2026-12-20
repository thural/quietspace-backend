package dev.thural.quietspace.domain.photo;

import dev.thural.quietspace.core.eventing.ProcessedEvent;
import dev.thural.quietspace.core.eventing.ProcessedEventRepository;
import dev.thural.quietspace.core.eventing.UserDeletedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Asynchronously removes photos orphaned by user deletion.
 *
 * <p>Replaces the former synchronous {@code UserServiceImpl → PhotoService}
 * call, breaking the {@code user → photo} write edge so the port dependency
 * stays one-way ({@code user → photo.api}). Idempotent via
 * {@code processed_events}, following the notification listener pattern.</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PhotoCleanupListener {

    private static final String CONSUMER = "photo-cleanup";

    private final PhotoRepository photoRepository;
    private final ProcessedEventRepository processedEventRepository;

    @EventListener
    @Transactional
    public void onUserDeleted(UserDeletedEvent event) {
        if (processedEventRepository.existsByEventIdAndConsumer(event.getEventId(), CONSUMER)) {
            log.debug("Event {} already processed, skipping", event.getEventId());
            return;
        }
        log.info("Processing UserDeletedEvent for user {}", event.getAggregateId());
        photoRepository.deleteByEntityId(event.getUserId());
        processedEventRepository.save(ProcessedEvent.builder()
                .eventId(event.getEventId())
                .consumer(CONSUMER)
                .eventType(event.getEventType())
                .processedAt(java.time.OffsetDateTime.now())
                .build());
    }
}
