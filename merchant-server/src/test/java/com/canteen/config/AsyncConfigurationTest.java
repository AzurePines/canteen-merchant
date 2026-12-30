package com.canteen.config;

import org.junit.jupiter.api.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AsyncConfigurationTest {

    @Test
    void orderPushExecutor_shouldUseBoundedPoolAndCallerRunsPolicy() {
        AsyncConfiguration configuration = new AsyncConfiguration();
        ThreadPoolTaskExecutor executor = configuration.orderPushExecutor();
        try {
            assertEquals(2, executor.getCorePoolSize());
            assertEquals(4, executor.getMaxPoolSize());
            assertEquals(100, executor.getQueueCapacity());
            assertEquals("order-push-", executor.getThreadNamePrefix());
            assertEquals(60, executor.getKeepAliveSeconds());
            assertTrue(executor.getThreadPoolExecutor().getRejectedExecutionHandler() instanceof ThreadPoolExecutor.CallerRunsPolicy);
        } finally {
            executor.shutdown();
        }
    }
}
