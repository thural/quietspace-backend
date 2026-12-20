package dev.thural.quietspace.core.messaging;

import dev.thural.quietspace.core.eventing.OutboxEvent;
import dev.thural.quietspace.core.eventing.OutboxEventRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OutboxEventPollerTest {

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private OutboxEventPublisher outboxEventPublisher;

    @InjectMocks
    private OutboxEventPoller poller;

    @Test
    void pollAndPublish_publishesAndMarksEveryUnpublishedEvent() {
        OutboxEvent first = event();
        OutboxEvent second = event();
        when(outboxEventRepository.findUnpublishedEvents(PageRequest.of(0, 100)))
                .thenReturn(new PageImpl<>(List.of(first, second)));

        poller.pollAndPublish();

        verify(outboxEventPublisher).publish(first);
        verify(outboxEventPublisher).publish(second);
        verify(outboxEventRepository).markAsPublished(eq(first.getId()), any(OffsetDateTime.class));
        verify(outboxEventRepository).markAsPublished(eq(second.getId()), any(OffsetDateTime.class));
    }

    @Test
    void pollAndPublish_givenPublishFailure_leavesEventUnpublishedAndContinues() {
        OutboxEvent failing = event();
        OutboxEvent succeeding = event();
        when(outboxEventRepository.findUnpublishedEvents(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(failing, succeeding)));
        doThrow(new RuntimeException("broker unavailable")).when(outboxEventPublisher).publish(failing);

        poller.pollAndPublish();

        verify(outboxEventRepository, never()).markAsPublished(eq(failing.getId()), any(OffsetDateTime.class));
        verify(outboxEventPublisher).publish(succeeding);
        verify(outboxEventRepository).markAsPublished(eq(succeeding.getId()), any(OffsetDateTime.class));
    }

    @Test
    void pollAndPublish_givenNoUnpublishedEvents_doesNothing() {
        when(outboxEventRepository.findUnpublishedEvents(any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        poller.pollAndPublish();

        verify(outboxEventPublisher, never()).publish(any());
        verify(outboxEventRepository, never()).markAsPublished(any(), any());
    }

    private OutboxEvent event() {
        return OutboxEvent.builder()
                .id(UUID.randomUUID())
                .aggregateType("User")
                .aggregateId(UUID.randomUUID())
                .eventType("UserRegistered")
                .payload("{}")
                .createdAt(OffsetDateTime.now())
                .build();
    }
}
