package com.nova.anonymousplanet.logging.task;

import org.slf4j.MDC;
import org.springframework.core.task.TaskDecorator;
import org.springframework.core.task.support.ContextPropagatingTaskDecorator;

import java.util.Map;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.logging.task
 * fileName : MdcTaskDecorator
 * author : Jinhong Min
 * date : 2026-12-11
 * description :
 * 작업을 맡기는 스레드의 MDC(trace id, 사용자 정보 등)를 작업 스레드로 복사한다.
 * - {@code @Async} 메서드처럼 스레드 풀에서 실행되는 로그에도 같은 trace id가 붙는다.
 * - 현재 추적 정보도 함께 넘겨, 작업 안의 Feign·Kafka 호출이 같은 trace id로 이어진다.
 * - 작업이 끝나면 작업 스레드의 MDC를 원래대로 돌려 다음 작업에 섞이지 않게 한다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-11      Jinhong Min      최초 생성
 * 2026-12-15      Jinhong Min      MDC와 함께 현재 추적 정보(Observation)도 전달
 * ==============================================
 */
public class MdcTaskDecorator implements TaskDecorator {

    private final TaskDecorator tracePropagation = new ContextPropagatingTaskDecorator();

    @Override
    public Runnable decorate(Runnable runnable) {
        Map<String, String> callerContext = MDC.getCopyOfContextMap(); // 작업을 맡기는 스레드에서 실행됨
        Runnable traced = tracePropagation.decorate(runnable);
        return () -> {
            Map<String, String> previous = MDC.getCopyOfContextMap();
            setContext(callerContext);
            try {
                traced.run();
            } finally {
                setContext(previous);
            }
        };
    }

    private static void setContext(Map<String, String> context) {
        if (context == null || context.isEmpty()) {
            MDC.clear();
        } else {
            MDC.setContextMap(context);
        }
    }
}
