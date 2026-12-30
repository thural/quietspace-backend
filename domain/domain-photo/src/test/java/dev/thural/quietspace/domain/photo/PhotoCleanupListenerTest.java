package dev.thural.quietspace.domain.photo;

import dev.thural.quietspace.core.eventing.EventEnvelope;
import dev.thural.quietspace.core.eventing.ProcessedEvent;
import dev.thural.quietspace.core.eventing.ProcessedEventRepository;
import dev.thural.quietspace.core.eventing.UserDeletedEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PhotoCleanupListenerTest {

    @Mock
    private PhotoRepository photoRepository;

    @Mock
    private ProcessedEventRepository processedEventRepository;

    @InjectMocks
    private PhotoCleanupListener listener;

    @Test
    void onUserDeleted_givenFreshEvent_shouldDeletePhotosAndMarkProcessed() {
        var userId = UUID.randomUUID();
        var envelope = EventEnvelope.create("User", userId, new UserDeletedEvent(userId));
        when(processedEventRepository.existsByEventIdAndConsumer(envelope.eventId(), "photo-cleanup")).thenReturn(false);

        listener.onUserDeleted(envelope);

        verify(photoRepository).deleteByEntityId(userId);
        var captor = ArgumentCaptor.forClass(ProcessedEvent.class);
        verify(processedEventRepository).save(captor.capture());
        assertThat(captor.getValue().getConsumer()).isEqualTo("photo-cleanup");
        assertThat(captor.getValue().getEventId()).isEqualTo(envelope.eventId());
    }

    @Test
    void onUserDeleted_givenAlreadyProcessedEvent_shouldSkipDeletion() {
        var userId = UUID.randomUUID();
        var envelope = EventEnvelope.create("User", userId, new UserDeletedEvent(userId));
        when(processedEventRepository.existsByEventIdAndConsumer(envelope.eventId(), "photo-cleanup")).thenReturn(true);

        listener.onUserDeleted(envelope);

        verify(photoRepository, never()).deleteByEntityId(any());
        verify(processedEventRepository, never()).save(any());
    }
}
