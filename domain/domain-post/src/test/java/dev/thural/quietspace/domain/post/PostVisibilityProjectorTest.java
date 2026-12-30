package dev.thural.quietspace.domain.post;

import dev.thural.quietspace.core.eventing.EventEnvelope;
import dev.thural.quietspace.core.eventing.ProcessedEvent;
import dev.thural.quietspace.core.eventing.ProcessedEventRepository;
import dev.thural.quietspace.core.eventing.UserFollowedEvent;
import dev.thural.quietspace.core.eventing.UserPrivacyChangedEvent;
import dev.thural.quietspace.core.eventing.UserRegisteredEvent;
import dev.thural.quietspace.core.eventing.UserUnfollowedEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PostVisibilityProjectorTest {

    @Mock
    private PostAuthorVisibilityRepository visibilityRepository;
    @Mock
    private ViewerAuthorAccessRepository accessRepository;
    @Mock
    private ProcessedEventRepository processedEventRepository;

    @InjectMocks
    private PostVisibilityProjector projector;

    @Test
    void onUserRegistered_shouldInsertDefaultPublicRow() {
        UUID userId = UUID.randomUUID();
        var envelope = EventEnvelope.create("User", userId,
                new UserRegisteredEvent(userId, "u", "u@test.com", "123456"));
        when(processedEventRepository.existsByEventIdAndConsumer(any(), any())).thenReturn(false);
        when(visibilityRepository.findById(userId)).thenReturn(Optional.empty());

        projector.onUserRegistered(envelope);

        var captor = ArgumentCaptor.forClass(PostAuthorVisibility.class);
        verify(visibilityRepository).save(captor.capture());
        assertThat(captor.getValue().getAuthorId()).isEqualTo(userId);
        assertThat(captor.getValue().getIsPrivate()).isFalse();

        var processedCaptor = ArgumentCaptor.forClass(ProcessedEvent.class);
        verify(processedEventRepository).save(processedCaptor.capture());
        assertThat(processedCaptor.getValue().getConsumer()).isEqualTo("post-visibility");
    }

    @Test
    void onUserPrivacyChanged_shouldUpsertRow() {
        UUID userId = UUID.randomUUID();
        var envelope = EventEnvelope.create("User", userId,
                new UserPrivacyChangedEvent(userId, true));
        when(processedEventRepository.existsByEventIdAndConsumer(any(), any())).thenReturn(false);
        when(visibilityRepository.findById(userId)).thenReturn(Optional.empty());

        projector.onUserPrivacyChanged(envelope);

        var captor = ArgumentCaptor.forClass(PostAuthorVisibility.class);
        verify(visibilityRepository).save(captor.capture());
        assertThat(captor.getValue().getIsPrivate()).isTrue();
    }

    @Test
    void onUserFollowed_shouldInsertAccessEdge() {
        UUID followerId = UUID.randomUUID();
        UUID followedId = UUID.randomUUID();
        var envelope = EventEnvelope.create("User", followedId,
                new UserFollowedEvent(followerId, followedId));
        when(processedEventRepository.existsByEventIdAndConsumer(any(), any())).thenReturn(false);
        when(accessRepository.existsByViewerIdAndAuthorId(followerId, followedId)).thenReturn(false);

        projector.onUserFollowed(envelope);

        verify(accessRepository).save(any(ViewerAuthorAccess.class));
    }

    @Test
    void onUserFollowed_givenExistingEdge_shouldNotDuplicate() {
        UUID followerId = UUID.randomUUID();
        UUID followedId = UUID.randomUUID();
        var envelope = EventEnvelope.create("User", followedId,
                new UserFollowedEvent(followerId, followedId));
        when(processedEventRepository.existsByEventIdAndConsumer(any(), any())).thenReturn(false);
        when(accessRepository.existsByViewerIdAndAuthorId(followerId, followedId)).thenReturn(true);

        projector.onUserFollowed(envelope);

        verify(accessRepository, never()).save(any());
    }

    @Test
    void onUserUnfollowed_shouldDeleteAccessEdge() {
        UUID followerId = UUID.randomUUID();
        UUID followedId = UUID.randomUUID();
        var envelope = EventEnvelope.create("User", followedId,
                new UserUnfollowedEvent(followerId, followedId));
        when(processedEventRepository.existsByEventIdAndConsumer(any(), any())).thenReturn(false);

        projector.onUserUnfollowed(envelope);

        verify(accessRepository).deleteByViewerIdAndAuthorId(followerId, followedId);
    }

    @Test
    void onEvent_givenAlreadyProcessed_shouldSkip() {
        UUID userId = UUID.randomUUID();
        var envelope = EventEnvelope.create("User", userId,
                new UserPrivacyChangedEvent(userId, true));
        when(processedEventRepository.existsByEventIdAndConsumer(any(), any())).thenReturn(true);

        projector.onUserPrivacyChanged(envelope);

        verify(visibilityRepository, never()).findById(any());
        verify(visibilityRepository, never()).save(any());
    }
}
