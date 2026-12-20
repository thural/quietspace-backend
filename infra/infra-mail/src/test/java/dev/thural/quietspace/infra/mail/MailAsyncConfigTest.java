package dev.thural.quietspace.infra.mail;

import org.junit.jupiter.api.Test;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class MailAsyncConfigTest {

    @Test
    void emailExecutor_runsTasksOnVirtualThreads() throws Exception {
        var config = new MailAsyncConfig();
        ExecutorService executor = config.emailExecutor();
        try {
            assertThat(executor.submit(() -> Thread.currentThread().isVirtual()).get(5, TimeUnit.SECONDS))
                    .isTrue();
        } finally {
            executor.shutdownNow();
        }
    }
}
