package com.example.leave.config;

import java.util.Map;

import org.slf4j.MDC;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskDecorator;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * Turns on {@code @Async} and provides the threads for notifications.
 */
@Configuration
@EnableAsync
public class AsyncConfig {

    /** Name to use in {@code @Async}, so notifications always run on their own threads. */
    public static final String NOTIFICATION_EXECUTOR = "notificationExecutor";

    /**
     * A small pool of its own: a slow mail server can keep these threads busy, but never the ones that
     * answer requests. Up to 500 emails wait in the queue, which limits the memory they can use.
     *
     * @return the threads that send notifications, named {@code notify-1}, {@code notify-2}, ...
     */
    @Bean(NOTIFICATION_EXECUTOR)
    public ThreadPoolTaskExecutor notificationExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setThreadNamePrefix("notify-");
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(500);
        executor.setTaskDecorator(copyRequestId());
        // On shutdown, send the waiting emails first, but do not hold up the shutdown for longer.
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(20);
        return executor;
    }

    /**
     * The request ID for the log belongs to the request's thread. This takes it along to the notification
     * thread, so an email can be traced back to the request that caused it.
     */
    private static TaskDecorator copyRequestId() {
        return task -> {
            Map<String, String> context = MDC.getCopyOfContextMap();
            return () -> {
                if (context != null) {
                    MDC.setContextMap(context);
                }
                try {
                    task.run();
                } finally {
                    MDC.clear();
                }
            };
        };
    }
}
