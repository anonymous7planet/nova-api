package com.nova.anonymousplanet.gateway.service.jwt;

import com.nova.anonymousplanet.gateway.configuration.RedisConfiguration;
import com.nova.anonymousplanet.gateway.dto.RefreshTokenStoreDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.GenericJacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializer;
import tools.jackson.databind.jsontype.BasicPolymorphicTypeValidator;

import java.nio.charset.StandardCharsets;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * gateway JwtRefreshTokenStore: auth가 저장한 세션 형식을 올바르게 읽는지 검사
 */
class JwtRefreshTokenStoreTest {

    private static final String UUID = "user-uuid";
    private static final String DEVICE_ID = "device-1";
    private static final String ROOT_KEY = "refresh:" + UUID;

    private HashOperations<String, Object, Object> hashOperations;
    private JwtRefreshTokenStore store;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        RedisTemplate<String, Object> redisTemplate = mock(RedisTemplate.class);
        hashOperations = mock(HashOperations.class);
        when(redisTemplate.opsForHash()).thenReturn(hashOperations);
        store = new JwtRefreshTokenStore(redisTemplate);
    }

    /** auth JwtRefreshTokenStore.toSessionData와 같은 형식 */
    private static Map<String, String> authSessionData() {
        Map<String, String> data = new HashMap<>();
        data.put("userId", "42");
        data.put("refreshToken", "refresh-token");
        data.put("deviceId", DEVICE_ID);
        data.put("role", "USER");
        data.put("userStatus", "ACTIVE");
        return data;
    }

    @Test
    @DisplayName("Key는 refresh:{uuid}, Field는 deviceId로 조회한다 (auth와 같은 형식)")
    void readsAuthKeyFormat() {
        when(hashOperations.get(ROOT_KEY, DEVICE_ID)).thenReturn(authSessionData());

        Optional<RefreshTokenStoreDto.GetResponse> result = store.get(new RefreshTokenStoreDto.GetRequest(UUID, DEVICE_ID));

        verify(hashOperations).get(ROOT_KEY, DEVICE_ID);
        assertEquals(Optional.of(new RefreshTokenStoreDto.GetResponse(42L, "ACTIVE")), result);
    }

    @Test
    @DisplayName("세션이 없으면 빈 값을 돌려준다")
    void returnsEmptyWhenNoSession() {
        when(hashOperations.get(ROOT_KEY, DEVICE_ID)).thenReturn(null);

        assertTrue(store.get(new RefreshTokenStoreDto.GetRequest(UUID, DEVICE_ID)).isEmpty());
    }

    @Test
    @DisplayName("값이 Map 형식이 아니면 손상된 세션으로 보고 빈 값을 돌려준다")
    void returnsEmptyWhenNotMap() {
        when(hashOperations.get(ROOT_KEY, DEVICE_ID)).thenReturn("broken");

        assertTrue(store.get(new RefreshTokenStoreDto.GetRequest(UUID, DEVICE_ID)).isEmpty());
    }

    @Test
    @DisplayName("userId나 userStatus가 없으면 빈 값을 돌려준다")
    void returnsEmptyWhenRequiredFieldMissing() {
        Map<String, String> noUserId = authSessionData();
        noUserId.remove("userId");
        Map<String, String> noStatus = authSessionData();
        noStatus.remove("userStatus");
        when(hashOperations.get(ROOT_KEY, DEVICE_ID)).thenReturn(noUserId, noStatus);

        assertTrue(store.get(new RefreshTokenStoreDto.GetRequest(UUID, DEVICE_ID)).isEmpty());
        assertTrue(store.get(new RefreshTokenStoreDto.GetRequest(UUID, DEVICE_ID)).isEmpty());
    }

    @Test
    @DisplayName("userId가 숫자가 아니면 빈 값을 돌려준다")
    void returnsEmptyWhenUserIdNotNumber() {
        Map<String, String> data = authSessionData();
        data.put("userId", "abc");
        when(hashOperations.get(ROOT_KEY, DEVICE_ID)).thenReturn(data);

        assertTrue(store.get(new RefreshTokenStoreDto.GetRequest(UUID, DEVICE_ID)).isEmpty());
    }

    @Test
    @DisplayName("Redis 연동에 실패하면 IllegalStateException을 던진다")
    void throwsWhenRedisFails() {
        when(hashOperations.get(ROOT_KEY, DEVICE_ID)).thenThrow(new RuntimeException("connection refused"));

        assertThrows(IllegalStateException.class, () -> store.get(new RefreshTokenStoreDto.GetRequest(UUID, DEVICE_ID)));
    }

    @Test
    @DisplayName("auth 직렬화(JSON)로 저장한 값을 gateway Redis 설정으로 읽으면 같은 Map이 된다")
    @SuppressWarnings("unchecked")
    void gatewaySerializerReadsAuthSerializedValue() {
        // auth RedisConfiguration의 Hash Value 직렬화 방식 (auth 설정과 같게 유지)
        byte[] storedByAuth = GenericJacksonJsonRedisSerializer.builder()
                .enableDefaultTyping(BasicPolymorphicTypeValidator.builder()
                        .allowIfSubType("java.util.")
                        .allowIfSubType("java.lang.")
                        .allowIfSubType("com.nova.anonymousplanet.")
                        .build())
                .build()
                .serialize(authSessionData());

        RedisTemplate<String, Object> gatewayTemplate =
                new RedisConfiguration().redisTemplate(mock(LettuceConnectionFactory.class));
        RedisSerializer<Object> hashValueSerializer = (RedisSerializer<Object>) gatewayTemplate.getHashValueSerializer();
        RedisSerializer<Object> hashKeySerializer = (RedisSerializer<Object>) gatewayTemplate.getHashKeySerializer();

        Object readByGateway = hashValueSerializer.deserialize(storedByAuth);

        assertEquals(authSessionData(), readByGateway);
        // Hash Key(deviceId)도 auth처럼 순수 문자열로 직렬화되어야 같은 Field를 찾는다
        assertEquals(DEVICE_ID, new String(hashKeySerializer.serialize(DEVICE_ID)));
    }

    @Test
    @DisplayName("업그레이드 전(Jackson 2) 형식으로 저장된 세션도 그대로 읽는다 → 배포 후 재로그인 불필요")
    @SuppressWarnings("unchecked")
    void readsSessionStoredBeforeUpgrade() {
        // Spring Boot 3 시절 GenericJackson2JsonRedisSerializer 가 저장하던 형식
        byte[] legacy = ("{\"@class\":\"java.util.HashMap\",\"userId\":\"42\",\"refreshToken\":\"refresh-token\","
                + "\"deviceId\":\"" + DEVICE_ID + "\",\"role\":\"USER\",\"userStatus\":\"ACTIVE\"}").getBytes(StandardCharsets.UTF_8);

        RedisSerializer<Object> hashValueSerializer = (RedisSerializer<Object>) new RedisConfiguration()
                .redisTemplate(mock(LettuceConnectionFactory.class)).getHashValueSerializer();

        assertEquals(authSessionData(), hashValueSerializer.deserialize(legacy));
    }
}
