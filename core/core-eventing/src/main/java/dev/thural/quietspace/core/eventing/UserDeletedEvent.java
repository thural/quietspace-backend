package dev.thural.quietspace.core.eventing;

import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class UserDeletedEvent extends DomainEvent {

    private UUID userId;

    public UserDeletedEvent() {
        setEventType("UserDeleted");
    }

    public UserDeletedEvent(UUID userId) {
        this();
        setAggregateType("User");
        setAggregateId(userId);
        this.userId = userId;
    }
}
