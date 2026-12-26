package dev.thural.quietspace.core.eventing;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class UserPrivacyChangedEvent extends DomainEvent {

    private UUID userId;
    @JsonProperty("private")
    private boolean isPrivate;

    public UserPrivacyChangedEvent() {
        setEventType("UserPrivacyChanged");
    }

    public UserPrivacyChangedEvent(UUID userId, boolean isPrivate) {
        this();
        setAggregateType("User");
        setAggregateId(userId);
        this.userId = userId;
        this.isPrivate = isPrivate;
    }
}
