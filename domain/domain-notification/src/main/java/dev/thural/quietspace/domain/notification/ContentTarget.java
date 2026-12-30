package dev.thural.quietspace.domain.notification;

/**
 * Canonical notification content target kind. Wire content types are parsed
 * once at the boundary into one of the permitted immutable variants.
 */
public sealed interface ContentTarget
        permits PostTarget, CommentTarget, MessageTarget, UserTarget {

    String POST_URN = "urn:quietspace:post";
    String COMMENT_URN = "urn:quietspace:comment";
    String MESSAGE_URN = "urn:quietspace:message";
    String USER_URN = "urn:quietspace:user";

    static ContentTarget parse(String contentUrn) {
        String canonical = canonicalUrn(contentUrn);
        return switch (canonical) {
            case POST_URN -> new PostTarget();
            case COMMENT_URN -> new CommentTarget();
            case MESSAGE_URN -> new MessageTarget();
            case USER_URN -> new UserTarget();
            default -> throw new IllegalArgumentException("Unknown content target: " + contentUrn);
        };
    }

    private static String canonicalUrn(String contentUrn) {
        if (contentUrn == null || contentUrn.isBlank()) {
            throw new IllegalArgumentException("Content target must not be blank");
        }
        return switch (contentUrn) {
            case "POST" -> POST_URN;
            case "COMMENT" -> COMMENT_URN;
            case "MESSAGE" -> MESSAGE_URN;
            case "USER" -> USER_URN;
            default -> contentUrn;
        };
    }
}
