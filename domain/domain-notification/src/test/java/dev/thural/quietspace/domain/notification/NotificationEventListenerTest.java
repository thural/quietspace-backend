package dev.thural.quietspace.domain.notification;

import dev.thural.quietspace.core.eventing.*;
import dev.thural.quietspace.core.shared.enums.ReactionType;
import dev.thural.quietspace.domain.notification.dto.NotificationResponse;
import dev.thural.quietspace.domain.notification.port.NotificationCommentPort;
import dev.thural.quietspace.domain.notification.port.NotificationPostPort;
import dev.thural.quietspace.infra.mail.EmailEvent;
import dev.thural.quietspace.infra.mail.EmailEventPublisher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.util.UUID;

import static dev.thural.quietspace.core.messaging.constant.WebSocketPaths.NOTIFICATION_SUBJECT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NotificationEventListenerTest {

    @Mock
    private NotificationRepository notificationRepository;
    @Mock
    private NotificationMapper notificationMapper;
    @Mock
    private NotificationCommentPort commentPort;
    @Mock
    private NotificationPostPort postPort;
    @Mock
    private SimpMessagingTemplate template;
    @Mock
    private ProcessedEventRepository processedEventRepository;
    @Mock
    private EmailEventPublisher emailEventPublisher;

    @InjectMocks
    private NotificationEventListener listener;

    private Notification saved(String type) {
        return Notification.builder()
                .id(UUID.randomUUID())
                .notificationType(NotificationType.valueOf(type))
                .build();
    }

    private EventEnvelope envelope(DomainEvent payload) {
        return EventEnvelope.create("Test", UUID.randomUUID(), payload);
    }

    private void stubCommon(Notification notification) {
        when(processedEventRepository.existsByEventIdAndConsumer(any(), any())).thenReturn(false);
        when(notificationRepository.save(any(Notification.class))).thenReturn(notification);
        when(notificationMapper.toResponse(any(Notification.class)))
                .thenReturn(new NotificationResponse(null, null, null, null, null, null, null, null, null));
    }

    @Test
    void onUserRegistered_shouldSaveWelcomeNotification() {
        var event = new UserRegisteredEvent(UUID.randomUUID(), "user", "u@x.com", "123456");
        stubCommon(saved("FOLLOW_REQUEST"));

        listener.onUserRegistered(envelope(event));

        verify(notificationRepository).save(any(Notification.class));
        verify(emailEventPublisher).publish(any(EmailEvent.class));
        var captor = ArgumentCaptor.forClass(ProcessedEvent.class);
        verify(processedEventRepository).save(captor.capture());
        assertThat(captor.getValue().getConsumer()).isEqualTo("notification");
    }

    @Test
    void onUserRegistered_givenAlreadyProcessed_shouldSkip() {
        var event = new UserRegisteredEvent(UUID.randomUUID(), "user", "u@x.com", "123456");
        when(processedEventRepository.existsByEventIdAndConsumer(any(), any())).thenReturn(true);

        listener.onUserRegistered(envelope(event));

        verify(notificationRepository, never()).save(any(Notification.class));
        verify(emailEventPublisher, never()).publish(any(EmailEvent.class));
    }

    @Test
    void onPostCreated_shouldMarkProcessed() {
        var event = new PostCreatedEvent(UUID.randomUUID(), UUID.randomUUID(), "t", "b");
        when(processedEventRepository.existsByEventIdAndConsumer(any(), any())).thenReturn(false);

        listener.onPostCreated(envelope(event));

        verify(processedEventRepository).save(any());
    }

    @Test
    void onCommentCreated_shouldNotifyPostOwner() {
        UUID postId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        var event = new CommentCreatedEvent(UUID.randomUUID(), postId, UUID.randomUUID(), "nice");
        stubCommon(saved("COMMENT"));
        when(postPort.findPostOwnerId(postId)).thenReturn(ownerId);

        listener.onCommentCreated(envelope(event));

        verify(postPort, times(1)).findPostOwnerId(postId);
        var captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        assertThat(captor.getValue().getNotificationType()).isEqualTo(NotificationType.COMMENT);
        assertThat(captor.getValue().getUserId()).isEqualTo(ownerId);
        assertThat(captor.getValue().getActorId()).isEqualTo(event.authorId());
        assertThat(captor.getValue().getContentId()).isEqualTo(event.commentId());
        verify(template).convertAndSendToUser(eq(ownerId.toString()), eq(NOTIFICATION_SUBJECT), any());
    }

    @Test
    void onReactionAdded_givenPostReaction_shouldNotifyPostOwner() {
        UUID contentId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        var event = new ReactionAddedEvent(UUID.randomUUID(), contentId,
                "urn:quietspace:post", ReactionType.LIKE, UUID.randomUUID());
        stubCommon(saved("POST_REACTION"));
        when(postPort.findPostOwnerId(contentId)).thenReturn(ownerId);

        listener.onReactionAdded(envelope(event));

        verify(postPort, times(1)).findPostOwnerId(contentId);
        var captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        assertThat(captor.getValue().getNotificationType()).isEqualTo(NotificationType.POST_REACTION);
        assertThat(captor.getValue().getUserId()).isEqualTo(ownerId);
        verify(template).convertAndSendToUser(eq(ownerId.toString()), eq(NOTIFICATION_SUBJECT), any());
    }

    @Test
    void onReactionAdded_givenCommentReaction_shouldNotifyCommentOwner() {
        UUID contentId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        var event = new ReactionAddedEvent(UUID.randomUUID(), contentId,
                "urn:quietspace:comment", ReactionType.LIKE, UUID.randomUUID());
        stubCommon(saved("COMMENT_REACTION"));
        when(commentPort.findCommentOwnerId(contentId)).thenReturn(ownerId);

        listener.onReactionAdded(envelope(event));

        verify(commentPort, times(1)).findCommentOwnerId(contentId);
        var captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        assertThat(captor.getValue().getNotificationType()).isEqualTo(NotificationType.COMMENT_REACTION);
        assertThat(captor.getValue().getUserId()).isEqualTo(ownerId);
        verify(template).convertAndSendToUser(eq(ownerId.toString()), eq(NOTIFICATION_SUBJECT), any());
    }

    @Test
    void onReactionAdded_givenLegacyBareContentType_shouldResolvePostTarget() {
        UUID contentId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        var event = new ReactionAddedEvent(UUID.randomUUID(), contentId,
                "POST", ReactionType.LIKE, UUID.randomUUID());
        stubCommon(saved("POST_REACTION"));
        when(postPort.findPostOwnerId(contentId)).thenReturn(ownerId);

        listener.onReactionAdded(envelope(event));

        verify(postPort).findPostOwnerId(contentId);
        var captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        assertThat(captor.getValue().getUserId()).isEqualTo(ownerId);
        assertThat(captor.getValue().getNotificationType()).isEqualTo(NotificationType.POST_REACTION);
    }

    @Test
    void onReactionAdded_givenMessageTarget_shouldRejectInsteadOfMisrouting() {
        var event = new ReactionAddedEvent(UUID.randomUUID(), UUID.randomUUID(),
                "urn:quietspace:message", ReactionType.LIKE, UUID.randomUUID());
        when(processedEventRepository.existsByEventIdAndConsumer(any(), any())).thenReturn(false);

        assertThatThrownBy(() -> listener.onReactionAdded(envelope(event)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported reaction content target");

        verify(notificationRepository, never()).save(any());
        verifyNoInteractions(commentPort, postPort, template);
    }

    @Test
    void onMessageSent_shouldMarkProcessed() {
        var event = new MessageSentEvent(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), "hi");
        when(processedEventRepository.existsByEventIdAndConsumer(any(), any())).thenReturn(false);

        listener.onMessageSent(envelope(event));

        verify(processedEventRepository).save(any());
    }

    @Test
    void onUserFollowed_shouldSaveFollowNotification() {
        var event = new UserFollowedEvent(UUID.randomUUID(), UUID.randomUUID());
        stubCommon(saved("FOLLOW_REQUEST"));

        listener.onUserFollowed(envelope(event));

        verify(notificationRepository).save(any(Notification.class));
        verify(processedEventRepository).save(any());
    }
}
