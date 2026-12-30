package dev.thural.quietspace.core.messaging.event;

/**
 * Retained only for non-chat protocol events that still use an enum
 * discriminator. Chat commands/server events and presence are modelled as
 * sealed/typed records instead.
 */
public enum EventType {
    SEEN_NOTIFICATION
}
