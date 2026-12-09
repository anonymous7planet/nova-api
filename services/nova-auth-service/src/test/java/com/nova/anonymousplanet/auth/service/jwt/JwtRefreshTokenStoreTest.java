package com.nova.anonymousplanet.auth.service.jwt;

import com.nova.anonymousplanet.auth.dto.v1.RefreshTokenStoreDto;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.constant.error.CommonErrorCode;
import com.nova.anonymousplanet.core.exception.category.ServerException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.RedisTemplate;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * JwtRefreshTokenStore 단위 테스트 (RedisTemplate mock)
 */
@ExtendWith(MockitoExtension.class)
class JwtRefreshTokenStoreTest {

    private static final String USER_UUID = "user-uuid-1";
    private static final String ROOT_KEY = "refresh:" + USER_UUID;
    private static final String DEVICE_ID = "device-1";
    private static final String REFRESH_TOKEN = "stored-refresh-token";

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private HashOperations<String, Object, Object> hashOperations;

    @InjectMocks
    private JwtRefreshTokenStore store;

    @BeforeEach
    void setUp() {
        lenient().doReturn(hashOperations).when(redisTemplate).opsForHash();
    }

    private static Map<String, String> sessionData() {
        Map<String, String> data = new HashMap<>();
        data.put("userId", "10");
        data.put("refreshToken", REFRESH_TOKEN);
        data.put("deviceId", DEVICE_ID);
        data.put("role", UserRoleCode.USER.getCode());
        data.put("userStatus", UserStatusCode.NORMAL.getCode());
        return data;
    }

    private static RefreshTokenStoreDto.GetRequest getRequest() {
        return new RefreshTokenStoreDto.GetRequest(USER_UUID, DEVICE_ID);
    }

    private void givenStored(Object sessionData) {
        when(hashOperations.get(ROOT_KEY, DEVICE_ID)).thenReturn(sessionData);
    }

    @Nested
    @DisplayName("store (저장)")
    class Store {

        @Test
        @DisplayName("세션 데이터를 문자열 값으로 Hash에 저장하고(발급 시각 포함) 회원 Key에 만료 시간을 초 단위로 설정한다")
        @SuppressWarnings("unchecked")
        void storesSession() {
            long before = System.currentTimeMillis();
            store.store(new RefreshTokenStoreDto.StoreRequest(
                    10L, USER_UUID, DEVICE_ID, REFRESH_TOKEN, UserRoleCode.USER, UserStatusCode.NORMAL, 3_600L));
            long after = System.currentTimeMillis();

            ArgumentCaptor<Object> captor = ArgumentCaptor.forClass(Object.class);
            verify(hashOperations).put(eq(ROOT_KEY), eq(DEVICE_ID), captor.capture());
            Map<String, String> saved = new HashMap<>((Map<String, String>) captor.getValue());

            long issuedAt = Long.parseLong(saved.remove("issuedAt"));
            assertTrue(before <= issuedAt && issuedAt <= after);
            assertEquals(sessionData(), saved);
            verify(redisTemplate).expire(ROOT_KEY, 3_600L, TimeUnit.SECONDS);
        }

        @Test
        @DisplayName("Redis 연동에 실패하면 500(INFRASTRUCTURE_ERROR)이고 로그 정보에 토큰 값을 남기지 않는다")
        void redisFailure() {
            RedisConnectionFailureException cause = new RedisConnectionFailureException("연결 실패");
            doThrow(cause).when(hashOperations).put(any(), any(), any());

            ServerException e = assertThrows(ServerException.class, () -> store.store(new RefreshTokenStoreDto.StoreRequest(
                    10L, USER_UUID, DEVICE_ID, REFRESH_TOKEN, UserRoleCode.USER, UserStatusCode.NORMAL, 3_600L)));

            assertEquals(CommonErrorCode.INFRASTRUCTURE_ERROR, e.getErrorCode());
            assertEquals(cause, e.getCause());
            assertEquals(ROOT_KEY, e.getLogContext().get("key"));
            assertFalse(e.getLogContext().toString().contains(REFRESH_TOKEN));
            verify(redisTemplate, never()).expire(any(), anyLong(), any());
        }
    }

    @Nested
    @DisplayName("get (조회)")
    class Get {

        @Test
        @DisplayName("저장된 세션을 응답으로 변환한다")
        void found() {
            givenStored(sessionData());

            Optional<RefreshTokenStoreDto.GetResponse> result = store.get(getRequest());

            assertEquals(Optional.of(new RefreshTokenStoreDto.GetResponse(
                    USER_UUID, DEVICE_ID, 10L, REFRESH_TOKEN, UserRoleCode.USER, UserStatusCode.NORMAL, null)), result);
        }

        @Test
        @DisplayName("발급 시각이 있으면 함께 읽고, 없으면(이전 형식) null로 읽는다")
        void readsIssuedAt() {
            Map<String, String> data = sessionData();
            data.put("issuedAt", "1700000000000");
            givenStored(data);

            assertEquals(1_700_000_000_000L, store.get(getRequest()).orElseThrow().issuedAt());
        }

        @Test
        @DisplayName("세션이 없으면 empty")
        void notFound() {
            givenStored(null);

            assertTrue(store.get(getRequest()).isEmpty());
        }

        @Test
        @DisplayName("세션 데이터에 deviceId가 없으면 Hash Field(deviceId)를 사용한다")
        void deviceIdFallback() {
            Map<String, String> data = sessionData();
            data.remove("deviceId");
            givenStored(data);

            assertEquals(DEVICE_ID, store.get(getRequest()).orElseThrow().deviceId());
        }

        @Test
        @DisplayName("필수 값(refreshToken)이 없으면 손상된 세션으로 보고 empty")
        void missingRequiredField() {
            Map<String, String> data = sessionData();
            data.remove("refreshToken");
            givenStored(data);

            assertTrue(store.get(getRequest()).isEmpty());
        }

        @Test
        @DisplayName("권한 코드값이 잘못되면 손상된 세션으로 보고 empty")
        void invalidRoleCode() {
            Map<String, String> data = sessionData();
            data.put("role", "WRONG_ROLE");
            givenStored(data);

            assertTrue(store.get(getRequest()).isEmpty());
        }

        @Test
        @DisplayName("userId가 숫자가 아니면 손상된 세션으로 보고 empty")
        void invalidUserId() {
            Map<String, String> data = sessionData();
            data.put("userId", "abc");
            givenStored(data);

            assertTrue(store.get(getRequest()).isEmpty());
        }

        @Test
        @DisplayName("Map 형식이 아니면 손상된 세션으로 보고 empty")
        void notMap() {
            givenStored("문자열 값");

            assertTrue(store.get(getRequest()).isEmpty());
        }

        @Test
        @DisplayName("Redis 연동에 실패하면 500(INFRASTRUCTURE_ERROR)")
        void redisFailure() {
            when(hashOperations.get(ROOT_KEY, DEVICE_ID)).thenThrow(new RedisConnectionFailureException("연결 실패"));

            ServerException e = assertThrows(ServerException.class, () -> store.get(getRequest()));

            assertEquals(CommonErrorCode.INFRASTRUCTURE_ERROR, e.getErrorCode());
        }
    }

    @Nested
    @DisplayName("getAll (전체 조회)")
    class GetAll {

        @Test
        @DisplayName("회원의 모든 기기 세션을 조회하고 손상된 세션은 건너뛴다")
        void skipsCorrupted() {
            Map<String, String> other = sessionData();
            other.put("deviceId", "device-2");
            Map<String, String> corrupted = sessionData();
            corrupted.remove("userId");

            Map<Object, Object> entries = new LinkedHashMap<>();
            entries.put(DEVICE_ID, sessionData());
            entries.put("device-2", other);
            entries.put("device-3", corrupted);
            when(hashOperations.entries(ROOT_KEY)).thenReturn(entries);

            List<RefreshTokenStoreDto.GetResponse> result = store.getAll(getRequest());

            assertEquals(List.of(DEVICE_ID, "device-2"),
                    result.stream().map(RefreshTokenStoreDto.GetResponse::deviceId).toList());
        }

        @Test
        @DisplayName("세션이 하나도 없으면 빈 목록")
        void empty() {
            when(hashOperations.entries(ROOT_KEY)).thenReturn(Map.of());

            assertEquals(List.of(), store.getAll(getRequest()));
        }
    }

    @Nested
    @DisplayName("validate (검증)")
    class Validate {

        @Test
        @DisplayName("저장된 토큰과 같으면 true")
        void matched() {
            givenStored(sessionData());

            assertTrue(store.validate(new RefreshTokenStoreDto.ValidateRequest(USER_UUID, DEVICE_ID, REFRESH_TOKEN)));
        }

        @Test
        @DisplayName("저장된 토큰과 다르면 false")
        void mismatched() {
            givenStored(sessionData());

            assertFalse(store.validate(new RefreshTokenStoreDto.ValidateRequest(USER_UUID, DEVICE_ID, "other-token")));
        }

        @Test
        @DisplayName("전달받은 토큰이 null이면 false")
        void nullToken() {
            givenStored(sessionData());

            assertFalse(store.validate(new RefreshTokenStoreDto.ValidateRequest(USER_UUID, DEVICE_ID, null)));
        }

        @Test
        @DisplayName("저장된 세션이 없으면 false")
        void noSession() {
            givenStored(null);

            assertFalse(store.validate(new RefreshTokenStoreDto.ValidateRequest(USER_UUID, DEVICE_ID, REFRESH_TOKEN)));
        }
    }

    @Nested
    @DisplayName("delete / deleteAll (삭제)")
    class Delete {

        @Test
        @DisplayName("기기 세션 하나만 Hash에서 삭제한다")
        void deleteOne() {
            when(hashOperations.delete(ROOT_KEY, DEVICE_ID)).thenReturn(1L);

            store.delete(new RefreshTokenStoreDto.DeleteRequest(USER_UUID, DEVICE_ID));

            verify(hashOperations).delete(ROOT_KEY, DEVICE_ID);
            verify(redisTemplate, never()).delete(any(String.class));
        }

        @Test
        @DisplayName("이미 없는 기기 세션을 삭제해도 예외가 나지 않는다")
        void deleteMissing() {
            when(hashOperations.delete(ROOT_KEY, DEVICE_ID)).thenReturn(0L);

            store.delete(new RefreshTokenStoreDto.DeleteRequest(USER_UUID, DEVICE_ID));

            verify(hashOperations).delete(ROOT_KEY, DEVICE_ID);
        }

        @Test
        @DisplayName("전체 삭제는 회원 Key를 통째로 삭제한다")
        void deleteAll() {
            when(redisTemplate.delete(ROOT_KEY)).thenReturn(true);

            store.deleteAll(new RefreshTokenStoreDto.DeleteRequest(USER_UUID, null));

            verify(redisTemplate).delete(ROOT_KEY);
        }

        @Test
        @DisplayName("전체 삭제 중 Redis 연동에 실패하면 500(INFRASTRUCTURE_ERROR)")
        void deleteAllFailure() {
            when(redisTemplate.delete(ROOT_KEY)).thenThrow(new RedisConnectionFailureException("연결 실패"));

            ServerException e = assertThrows(ServerException.class,
                    () -> store.deleteAll(new RefreshTokenStoreDto.DeleteRequest(USER_UUID, null)));

            assertEquals(CommonErrorCode.INFRASTRUCTURE_ERROR, e.getErrorCode());
        }
    }
}
