package dev.thural.quietspace.core.messaging;

import dev.thural.quietspace.core.eventing.OutboxEvent;
import dev.thural.quietspace.core.eventing.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Relays unpublished rows from {@code outbox_events} to RabbitMQ and marks
 * each row published only after the broker accepted it. Failures stay
 * unpublished for retry on a later poll; delivery is at-least-once.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxEventPoller {

    private final OutboxEventRepository outboxEventRepository;
    private final OutboxEventPublisher outboxEventPublisher;

    @Value("${quietspace.outbox.batch-size:100}")
    private int batchSize = 100;

    @Scheduled(fixedDelayString = "${quietspace.outbox.poll-interval-ms:5000}")
    public void pollAndPublish() {
        List<OutboxEvent> unpublishedEvents;
        try {
            unpublishedEvents = outboxEventRepository
                    .findUnpublishedEvents(PageRequest.of(0, batchSize))
                    .getContent();
        } catch (Exception e) {
            log.error("Failed to load unpublished outbox events", e);
            return;
        }

        if (unpublishedEvents.isEmpty()) {
            return;
        }

        log.debug("Relaying {} unpublished outbox events", unpublishedEvents.size());
        for (OutboxEvent event : unpublishedEvents) {
            try {
                outboxEventPublisher.publish(event);
                outboxEventRepository.markAsPublished(event.getId(), OffsetDateTime.now());
            } catch (Exception e) {
                log.error("Failed to publish outbox event {}: {}", event.getId(), e.getMessage(), e);
            }
        }
    }
}
