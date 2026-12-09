package com.nova.anonymousplanet.gateway.service.jwt;

import com.nova.anonymousplanet.gateway.dto.RefreshTokenStoreDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;


/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.service.jwt
 * fileName : JwtRefreshTokenStore
 * author : Jinhong Min
 * date : 2025-04-21
 * description : auth 서비스가 저장한 리프레시 토큰 세션을 읽는다. (gateway는 읽기만 한다)
 *
 * [용도] 인증이 필요한 요청마다 세션이 살아 있는지 확인하고, 하위 서비스에 넘길 userId·회원 상태를 가져온다.
 *        세션이 지워지면(로그아웃·정지·권한 변경) access 토큰이 만료 전이어도 즉시 막힌다.
 *
 * [저장 구조] auth 서비스 JwtRefreshTokenStore와 같다. 한쪽을 바꾸면 반드시 같이 바꿔야 한다.
 * - Key   : refresh:{userUuid}
 * - Field : deviceId
 * - Value : { userId, refreshToken, deviceId, role, userStatus }  (값은 모두 문자열)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-04-21      Jinhong Min      최초 생성
 * 2026-12-09      Jinhong Min      auth 저장 형식에 맞게 수정, 검증과 조회를 한 번의 조회로 통합, 로그 문구 한글화
 * ==============================================
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtRefreshTokenStore {

    // Redis Hash Value(세션 데이터) 안의 필드명 (auth와 동일)
    private static final String FIELD_USER_ID = "userId";
    private static final String FIELD_USER_STATUS = "userStatus";

    private final RedisTemplate<String, Object> redisTemplate;

    /**
     * 기기 세션을 조회한다.
     * @return 세션이 없거나 저장된 값이 손상되었으면 Optional.empty() (→ 401)
     * @throws IllegalStateException Redis 연동 실패
     */
    public Optional<RefreshTokenStoreDto.GetResponse> get(RefreshTokenStoreDto.GetRequest request) {
        String rootKey = request.getRootKey();
        Object sessionData;
        try {
            sessionData = redisTemplate.opsForHash().get(rootKey, request.deviceId());
        } catch (RuntimeException e) {
            throw new IllegalStateException("리프레시 토큰 세션 조회 실패 key=" + rootKey + ", deviceId=" + request.deviceId(), e);
        }

        if (sessionData == null) {
            log.debug("리프레시 토큰 세션 없음 key={}, deviceId={}", rootKey, request.deviceId());
            return Optional.empty();
        }
        return toResponse(rootKey, request.deviceId(), sessionData);
    }

    /**
     * Redis에서 읽은 세션 데이터 → 조회 응답
     * 형식이 다르거나 필수 값이 없으면 손상된 세션으로 보고 Optional.empty()를 반환한다.
     */
    private Optional<RefreshTokenStoreDto.GetResponse> toResponse(String rootKey, String deviceId, Object sessionData) {
        if (!(sessionData instanceof Map<?, ?> data)) {
            log.error("손상된 리프레시 토큰 세션: 형식 오류 key={}, deviceId={}, type={}",
                    rootKey, deviceId, sessionData.getClass().getName());
            return Optional.empty();
        }

        Object userId = data.get(FIELD_USER_ID);
        Object userStatus = data.get(FIELD_USER_STATUS);
        if (userId == null || userStatus == null) {
            log.error("손상된 리프레시 토큰 세션: 필수 값 누락 key={}, deviceId={}, fields={}",
                    rootKey, deviceId, data.keySet());
            return Optional.empty();
        }

        try {
            return Optional.of(new RefreshTokenStoreDto.GetResponse(
                    Long.parseLong(userId.toString()),
                    userStatus.toString()
            ));
        } catch (NumberFormatException e) {
            log.error("손상된 리프레시 토큰 세션: userId 숫자 변환 실패 key={}, deviceId={}", rootKey, deviceId);
            return Optional.empty();
        }
    }
}
