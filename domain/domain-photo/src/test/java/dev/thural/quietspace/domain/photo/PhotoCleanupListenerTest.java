package dev.thural.quietspace.domain.photo;

import dev.thural.quietspace.core.eventing.UserDeletedEvent;
import dev.thural.quietspace.core.eventing.ProcessedEventRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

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
        var event = new UserDeletedEvent(userId);
        when(processedEventRepository.existsByEventId(event.getEventId())).thenReturn(false);

        listener.onUserDeleted(event);

        verify(photoRepository).deleteByEntityId(userId);
        verify(processedEventRepository).save(any());
    }

    @Test
    void onUserDeleted_givenAlreadyProcessedEvent_shouldSkipDeletion() {
        var userId = UUID.randomUUID();
        var event = new UserDeletedEvent(userId);
        when(processedEventRepository.existsByEventId(event.getEventId())).thenReturn(true);

        listener.onUserDeleted(event);

        verify(photoRepository, never()).deleteByEntityId(any());
        verify(processedEventRepository, never()).save(any());
    }
}
