package com.nova.anonymousplanet.auth.service.jwt;

import com.nova.anonymousplanet.auth.dto.v1.RefreshTokenStoreDto;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.constant.error.CommonErrorCode;
import com.nova.anonymousplanet.core.exception.NovaApplicationException;
import com.nova.anonymousplanet.core.exception.category.ServerException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;


/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service.jwt
 * fileName : JwtRefreshTokenStore
 * author : Jinhong Min
 * date : 2025-04-21
 * description : 리프레시 토큰 세션을 Redis에 저장·조회·검증·삭제한다.
 *
 * [저장 구조] Redis Hash
 * - Key   : refresh:{userUuid}  (회원별 묶음)
 * - Field : deviceId            (기기별 세션)
 * - Value : { userId, refreshToken, deviceId, role, userStatus, issuedAt }
 *           issuedAt: 마지막 발급(로그인·재발급) 시각(epoch millis). 최대 기기 수 초과 시 가장 오래된 세션을 고르는 데 쓴다.
 *
 * [만료] 만료 시간은 Key(회원) 단위로 걸린다. 새 기기에서 로그인하면 그 회원의 모든 기기 세션 만료가 함께 연장되지만,
 *        refresh 토큰 자체의 만료(JWT exp)는 재발급 시 별도로 검증하므로 만료된 토큰이 다시 쓰이지는 않는다.
 *
 * [예외] Redis 연동 실패는 ServerException(INFRASTRUCTURE_ERROR, 500)으로 던지고, 로그는 공통 예외 핸들러가 남긴다.
 *        저장된 값이 손상된 경우에는 예외 대신 "세션 없음"으로 처리한다. (재발급 401 → 재로그인)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-04-21      Jinhong Min      최초 생성
 * 2026-12-08      Jinhong Min      구조 정비(필드명 상수화, 변환 로직 통합), 예외를 ServerException으로 변경,
 *                                  토큰 비교를 상수 시간 비교로 변경, 로그 문구 한글화
 * 2026-12-09      Jinhong Min      세션에 마지막 발급 시각(issuedAt) 저장
 * ==============================================
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtRefreshTokenStore {

    // Redis Hash Value(세션 데이터) 안의 필드명
    private static final String FIELD_USER_ID = "userId";
    private static final String FIELD_REFRESH_TOKEN = "refreshToken";
    private static final String FIELD_DEVICE_ID = "deviceId";
    private static final String FIELD_ROLE = "role";
    private static final String FIELD_USER_STATUS = "userStatus";
    private static final String FIELD_ISSUED_AT = "issuedAt";

    private final RedisTemplate<String, Object> redisTemplate;

    /**
     * 기기 세션을 저장한다. 같은 기기의 기존 세션은 덮어쓴다.
     * 만료 시간은 회원 Key 전체에 다시 설정된다.
     */
    public void store(RefreshTokenStoreDto.StoreRequest request) {
        String rootKey = request.getRootKey();
        try {
            redisTemplate.opsForHash().put(rootKey, request.deviceId(), toSessionData(request));
            redisTemplate.expire(rootKey, request.expirationSeconds(), TimeUnit.SECONDS);
            log.debug("리프레시 토큰 세션 저장 key={}, deviceId={}, 만료={}초", rootKey, request.deviceId(), request.expirationSeconds());
        } catch (RuntimeException e) {
            throw redisFailure("저장", rootKey, request.deviceId(), e);
        }
    }

    /**
     * 기기 세션을 조회한다.
     * @return 세션이 없거나 저장된 값이 손상되었으면 Optional.empty()
     */
    public Optional<RefreshTokenStoreDto.GetResponse> get(RefreshTokenStoreDto.GetRequest request) {
        String rootKey = request.getRootKey();
        Object sessionData;
        try {
            sessionData = redisTemplate.opsForHash().get(rootKey, request.deviceId());
        } catch (RuntimeException e) {
            throw redisFailure("조회", rootKey, request.deviceId(), e);
        }

        if (sessionData == null) {
            return Optional.empty();
        }
        return toResponse(request.userUuid(), request.deviceId(), sessionData);
    }

    /**
     * 회원의 모든 기기 세션을 조회한다. 손상된 세션은 건너뛴다.
     */
    public List<RefreshTokenStoreDto.GetResponse> getAll(RefreshTokenStoreDto.GetRequest request) {
        String rootKey = request.getRootKey();
        Map<Object, Object> sessions;
        try {
            sessions = redisTemplate.opsForHash().entries(rootKey);
        } catch (RuntimeException e) {
            throw redisFailure("전체 조회", rootKey, null, e);
        }

        if (sessions == null || sessions.isEmpty()) {
            return List.of();
        }

        List<RefreshTokenStoreDto.GetResponse> responses = new ArrayList<>(sessions.size());
        sessions.forEach((deviceId, sessionData) ->
                toResponse(request.userUuid(), String.valueOf(deviceId), sessionData).ifPresent(responses::add));
        return responses;
    }

    /**
     * 전달받은 리프레시 토큰이 Redis에 저장된 토큰과 같은지 검증한다.
     * 토큰 비교는 비교 시간으로 값을 추측할 수 없도록 상수 시간 비교를 사용한다.
     */
    public boolean validate(RefreshTokenStoreDto.ValidateRequest request) {
        Optional<RefreshTokenStoreDto.GetResponse> stored =
                get(new RefreshTokenStoreDto.GetRequest(request.userUuid(), request.deviceId()));

        if (stored.isEmpty()) {
            log.warn("리프레시 토큰 검증 실패: 저장된 세션 없음 userUuid={}, deviceId={}", request.userUuid(), request.deviceId());
            return false;
        }

        boolean matched = tokenEquals(stored.get().refreshToken(), request.refreshToken());
        if (!matched) {
            log.warn("리프레시 토큰 검증 실패: 저장된 토큰과 불일치 userUuid={}, deviceId={}", request.userUuid(), request.deviceId());
        }
        return matched;
    }

    /**
     * 기기 세션 하나를 삭제한다. (해당 기기 로그아웃)
     * 이미 없는 세션이어도 실패로 보지 않는다.
     */
    public void delete(RefreshTokenStoreDto.DeleteRequest request) {
        String rootKey = request.getRootKey();
        Long deletedCount;
        try {
            deletedCount = redisTemplate.opsForHash().delete(rootKey, request.deviceId());
        } catch (RuntimeException e) {
            throw redisFailure("삭제", rootKey, request.deviceId(), e);
        }

        if (deletedCount != null && deletedCount > 0) {
            log.debug("리프레시 토큰 세션 삭제 key={}, deviceId={}", rootKey, request.deviceId());
        } else {
            log.debug("삭제할 리프레시 토큰 세션 없음(이미 삭제됨) key={}, deviceId={}", rootKey, request.deviceId());
        }
    }

    /**
     * 회원의 모든 기기 세션을 삭제한다. (전체 로그아웃·강제 로그아웃)
     * 회원 상태(정지·탈퇴 등)나 권한이 바뀌면 반드시 호출해야 한다. (TokenService 클래스 주석 참고)
     */
    public void deleteAll(RefreshTokenStoreDto.DeleteRequest request) {
        String rootKey = request.getRootKey();
        Boolean deleted;
        try {
            deleted = redisTemplate.delete(rootKey);
        } catch (RuntimeException e) {
            throw redisFailure("전체 삭제", rootKey, null, e);
        }

        if (Boolean.TRUE.equals(deleted)) {
            log.info("회원의 모든 리프레시 토큰 세션 삭제 userUuid={}", request.userUuid());
        } else {
            log.debug("삭제할 리프레시 토큰 세션 없음 userUuid={}", request.userUuid());
        }
    }

    // ---------------------------------------------------------------------------------------------

    /**
     * 저장 요청 → Redis에 넣을 세션 데이터
     * 값은 모두 문자열로 저장한다. (JSON 직렬화 시 타입이 바뀌지 않도록)
     */
    private Map<String, String> toSessionData(RefreshTokenStoreDto.StoreRequest request) {
        Map<String, String> sessionData = new HashMap<>();
        sessionData.put(FIELD_USER_ID, String.valueOf(request.userId()));
        sessionData.put(FIELD_REFRESH_TOKEN, request.refreshToken());
        sessionData.put(FIELD_DEVICE_ID, request.deviceId());
        sessionData.put(FIELD_ROLE, request.role().getCode());
        sessionData.put(FIELD_USER_STATUS, request.userStatus().getCode());
        sessionData.put(FIELD_ISSUED_AT, String.valueOf(System.currentTimeMillis()));
        return sessionData;
    }

    /**
     * Redis에서 읽은 세션 데이터 → 조회 응답
     * 형식이 다르거나 필수 값이 없거나 코드값이 잘못된 경우 손상된 세션으로 보고 Optional.empty()를 반환한다.
     */
    private Optional<RefreshTokenStoreDto.GetResponse> toResponse(String userUuid, String deviceId, Object sessionData) {
        if (!(sessionData instanceof Map<?, ?> data)) {
            log.error("손상된 리프레시 토큰 세션: 형식 오류 userUuid={}, deviceId={}, type={}",
                    userUuid, deviceId, sessionData.getClass().getName());
            return Optional.empty();
        }

        String userId = stringValue(data, FIELD_USER_ID);
        String refreshToken = stringValue(data, FIELD_REFRESH_TOKEN);
        if (userId == null || refreshToken == null) {
            log.error("손상된 리프레시 토큰 세션: 필수 값 누락 userUuid={}, deviceId={}, fields={}",
                    userUuid, deviceId, data.keySet());
            return Optional.empty();
        }

        try {
            String storedDeviceId = stringValue(data, FIELD_DEVICE_ID);
            String issuedAt = stringValue(data, FIELD_ISSUED_AT); // 이전 형식 세션에는 없을 수 있다
            return Optional.of(new RefreshTokenStoreDto.GetResponse(
                    userUuid,
                    storedDeviceId != null ? storedDeviceId : deviceId,
                    Long.parseLong(userId),
                    refreshToken,
                    UserRoleCode.fromCode(stringValue(data, FIELD_ROLE)),
                    UserStatusCode.fromCode(stringValue(data, FIELD_USER_STATUS)),
                    issuedAt != null ? Long.parseLong(issuedAt) : null
            ));
        } catch (RuntimeException e) {
            // userId 숫자 변환 실패, 권한·상태 코드값 오류 등
            log.error("손상된 리프레시 토큰 세션: 값 변환 실패 userUuid={}, deviceId={}, 원인={}",
                    userUuid, deviceId, e.getMessage());
            return Optional.empty();
        }
    }

    private static String stringValue(Map<?, ?> data, String field) {
        Object value = data.get(field);
        return value == null ? null : value.toString();
    }

    /**
     * 상수 시간 문자열 비교 (null이면 불일치)
     */
    private static boolean tokenEquals(String stored, String given) {
        if (stored == null || given == null) {
            return false;
        }
        return MessageDigest.isEqual(stored.getBytes(StandardCharsets.UTF_8), given.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Redis 연동 실패 예외 (500 INFRASTRUCTURE_ERROR)
     * 토큰 값은 로그에 남기지 않는다.
     */
    private static NovaApplicationException redisFailure(String operation, String rootKey, String deviceId, RuntimeException cause) {
        NovaApplicationException exception = new ServerException(CommonErrorCode.INFRASTRUCTURE_ERROR, cause)
                .logContext("operation", "리프레시 토큰 세션 " + operation)
                .logContext("key", rootKey);
        if (deviceId != null) {
            exception.logContext("deviceId", deviceId);
        }
        return exception;
    }
}
