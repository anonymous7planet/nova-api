package com.nova.anonymousplanet.core.stream;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.util.Map;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.stream
 * fileName : StreamFunctionEnvironmentPostProcessor
 * author : Jinhong Min
 * date : 2027-01-02
 * description : Spring Cloud Stream 이 함수형 빈(Supplier·Function)을 스스로 찾아 Kafka 에 연결하지 않게 한다.
 * 연결할 함수는 spring.cloud.function.definition 에 적은 것만 쓴다 (Bus 는 스스로 적는다).
 * 끄지 않으면 라이브러리의 Supplier 빈을 메시지 생성 함수로 알고 연결해, Kafka 가 없으면 시작할 때 60초를 기다린다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-02      Jinhong Min      최초 생성
 * ==============================================
 */
public class StreamFunctionEnvironmentPostProcessor implements EnvironmentPostProcessor {

    static final String PROPERTY = "spring.cloud.stream.function.autodetect";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        // 가장 낮은 우선순위의 기본값이라, 설정에 적으면 그 값을 쓴다
        environment.getPropertySources().addLast(new MapPropertySource("novaStreamDefaults", Map.of(PROPERTY, "false")));
    }
}
