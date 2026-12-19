package com.campus.jobagent.common.audit;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * 操作日志异步线程池（成员2：文件安全与日志）。
 *
 * <p>日志写库是旁路动作，用独立小线程池隔离：即使数据库变慢或日志暴涨，也只会在队列里堆积，
 * 不会拖慢业务线程；队列满时由调用线程兜底执行（CallerRuns），保证日志不丢。
 */
@Configuration
public class OperationLogConfig {

    @Bean(name = "operationLogExecutor")
    public ThreadPoolTaskExecutor operationLogExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(2);
        executor.setQueueCapacity(2000);
        executor.setKeepAliveSeconds(60);
        executor.setThreadNamePrefix("op-log-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(10);
        // 队列满时退回调用线程执行，宁可稍微慢一点也不丢审计日志
        executor.setRejectedExecutionHandler(new java.util.concurrent.ThreadPoolExecutor.CallerRunsPolicy());
        executor.initialize();
        return executor;
    }
}
