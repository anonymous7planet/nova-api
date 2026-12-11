package com.nova.anonymousplanet.web.configuration;

import com.nova.anonymousplanet.web.handler.AsyncBaseExceptionHandler;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.task.TaskExecutionAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.task.TaskDecorator;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.web.configuration
 * fileName : NovaAsyncAutoConfiguration
 * author : Jinhong Min
 * date : 2026-12-10
 * description :
 * {@code @Async} 비동기 실행 설정
 * - 스레드 풀 "taskExecutor"(core 10, max 50, queue 100)를 등록한다.
 *   Boot 기본 실행기(applicationTaskExecutor)보다 먼저 등록되어 Boot 기본 실행기는 만들어지지 않는다.
 * - TaskDecorator 빈이 있으면 적용한다. nova-logging이 MDC(trace id 등)를 넘겨주는 MdcTaskDecorator를 등록한다.
 * - 비동기 메서드에서 던진 예외는 {@link AsyncBaseExceptionHandler}가 로그로 남긴다.
 * - 서비스가 "taskExecutor" 빈이나 {@link AsyncConfigurer} 빈을 직접 등록하면 그것을 쓴다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-05-07      Jinhong Min      최초 생성 (AsyncConfiguration)
 * 2026-12-10      Jinhong Min      auto-configuration으로 전환
 * 2026-12-11      Jinhong Min      TaskDecorator(MDC 전달) 적용
 * ==============================================
 */
@AutoConfiguration(before = TaskExecutionAutoConfiguration.class)
@EnableAsync
public class NovaAsyncAutoConfiguration {

    public static final String TASK_EXECUTOR_BEAN_NAME = "taskExecutor";

    /**
     * 비동기 작업에 사용할 스레드 풀.
     * ThreadPoolTaskExecutor 타입으로 등록해 Spring이 초기화·종료(남은 작업 정리)를 관리한다.
     */
    @Bean(name = TASK_EXECUTOR_BEAN_NAME)
    @ConditionalOnMissingBean(name = TASK_EXECUTOR_BEAN_NAME)
    public ThreadPoolTaskExecutor taskExecutor(ObjectProvider<TaskDecorator> taskDecorator) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(10);   // 기본적으로 유지하는 스레드 수
        executor.setMaxPoolSize(50);    // 최대 스레드 수
        executor.setQueueCapacity(100); // 대기 큐의 용량
        executor.setThreadNamePrefix("Async-Executor-");
        taskDecorator.ifUnique(executor::setTaskDecorator); // 작업을 맡긴 스레드의 MDC 등을 넘겨준다
        return executor;
    }

    /**
     * {@code @Async}가 위 스레드 풀과 공통 예외 처리기를 쓰도록 연결한다.
     */
    @Bean
    @ConditionalOnMissingBean(AsyncConfigurer.class)
    public AsyncConfigurer novaAsyncConfigurer(@Qualifier(TASK_EXECUTOR_BEAN_NAME) Executor taskExecutor) {
        return new AsyncConfigurer() {
            @Override
            public Executor getAsyncExecutor() {
                return taskExecutor;
            }

            @Override
            public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
                return new AsyncBaseExceptionHandler();
            }
        };
    }
}
