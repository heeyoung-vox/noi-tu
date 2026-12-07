package vn.io.vohuydang.noi_tu_backend.history;

import java.util.concurrent.ThreadPoolExecutor;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
class HistoryConfig {

    /**
     * One thread writes history and events, in order. The queue is bounded: if the database is down for long, extra
     * records are dropped (and logged by {@link GameRecorder}) instead of eating memory. Shutdown waits for the queue.
     */
    @Bean
    ThreadPoolTaskExecutor recorderExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setQueueCapacity(1000);
        executor.setThreadNamePrefix("recorder-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(10);
        return executor;
    }
}
