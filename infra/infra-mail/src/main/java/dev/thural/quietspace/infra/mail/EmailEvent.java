package dev.thural.quietspace.infra.mail;

import java.io.Serializable;
import java.util.Map;

public record EmailEvent(
        String to,
        String subject,
        String templateName,
        Map<String, Object> variables
) implements Serializable {}
