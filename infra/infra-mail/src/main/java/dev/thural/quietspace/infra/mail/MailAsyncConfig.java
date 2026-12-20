package dev.thural.quietspace.infra.mail;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.AsyncConfigurer;

import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Executor wiring for {@code @Async} mail delivery. Virtual threads match
 * ADR 002 and keep SMTP I/O from occupying platform threads.
 */
@Configuration
public class MailAsyncConfig implements AsyncConfigurer {

    @Bean(name = "emailExecutor")
    public ExecutorService emailExecutor() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }

    @Override
    public Executor getAsyncExecutor() {
        return emailExecutor();
    }
}
