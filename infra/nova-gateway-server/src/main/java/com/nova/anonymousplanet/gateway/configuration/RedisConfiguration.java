package com.nova.anonymousplanet.gateway.configuration;


import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.GenericJacksonJsonRedisSerializer;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;
import org.springframework.data.redis.serializer.StringRedisSerializer;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.configuration
 * fileName : RedisConfiguration
 * author : Jinhong Min
 * date : 2026-12-09
 * description : gateway Redis 설정
 *               auth 서비스가 저장한 리프레시 토큰 세션을 읽어야 하므로 직렬화 방식을 auth와 똑같이 맞춘다.
 *               (Key·Hash Key: 문자열, Value·Hash Value: JSON)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-09      Jinhong Min      auth와 직렬화 방식 통일 (Hash Key·Hash Value 직렬화 추가)
 * ==============================================
 */
@Configuration
public class RedisConfiguration {

    @Bean
    public RedisTemplate<String, Object> redisTemplate(LettuceConnectionFactory connectionFactory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);

        StringRedisSerializer stringSerializer = new StringRedisSerializer();
        // Jackson 3: 값의 타입 정보(@class)를 함께 저장한다. 역직렬화 가능한 타입은 java.util·java.lang·Nova 패키지로 제한(보안)
        // ⚠️ auth 와 gateway 가 같은 세션을 읽으므로 두 RedisConfiguration 의 설정이 같아야 한다
        GenericJacksonJsonRedisSerializer jsonSerializer = GenericJacksonJsonRedisSerializer.builder()
                .enableDefaultTyping(BasicPolymorphicTypeValidator.builder()
                        .allowIfSubType("java.util.")
                        .allowIfSubType("java.lang.")
                        .allowIfSubType("com.nova.anonymousplanet.")
                        .build())
                .build();

        template.setKeySerializer(stringSerializer);
        template.setValueSerializer(jsonSerializer);

        template.setHashKeySerializer(stringSerializer);
        template.setHashValueSerializer(jsonSerializer);

        template.afterPropertiesSet();
        return template;
    }
}
