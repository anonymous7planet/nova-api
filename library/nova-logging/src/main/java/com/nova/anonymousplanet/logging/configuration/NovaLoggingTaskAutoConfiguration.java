package com.nova.anonymousplanet.logging.configuration;

import com.nova.anonymousplanet.logging.task.MdcTaskDecorator;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.core.task.TaskDecorator;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.logging.configuration
 * fileName : NovaLoggingTaskAutoConfiguration
 * author : Jinhong Min
 * date : 2026-12-11
 * description :
 * 스레드 풀 작업에 MDC를 넘겨주는 {@link TaskDecorator} 등록
 * - nova-web의 taskExecutor({@code @Async})와 Boot 기본 실행기가 이 빈을 사용한다.
 * - 서비스가 TaskDecorator 빈을 직접 등록하면 그것을 쓴다.
 *   (여러 개를 함께 쓰려면 Spring의 CompositeTaskDecorator로 묶어 하나만 등록한다)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-11      Jinhong Min      최초 생성
 * ==============================================
 */
@AutoConfiguration
public class NovaLoggingTaskAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean(TaskDecorator.class)
    public MdcTaskDecorator mdcTaskDecorator() {
        return new MdcTaskDecorator();
    }
}
