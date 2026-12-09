package com.nova.anonymousplanet.gateway.dto;


/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway.dto
 * fileName : RefreshTokenStoreDto
 * author : Jinhong Min
 * date : 2025-04-22
 * description : 리프레시 토큰 세션(Redis) 조회 요청·응답 DTO
 *               Key 형식은 auth 서비스(RefreshTokenStoreDto)와 반드시 같아야 한다: refresh:{userUuid}
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-04-22      Jinhong Min      최초 생성
 * 2026-12-09      Jinhong Min      Key 형식을 auth와 맞춤(refresh:{userUuid}), 사용하지 않는 ValidateRequest 제거
 * ==============================================
 */
public record RefreshTokenStoreDto() {

    // Redis Key 접두사: refresh:{userUuid}
    private static final String ROOT_KEY_PREFIX = "refresh:";

    public record GetRequest(
        String userUuid,
        String deviceId
    ) {
        public String getRootKey() {
            return ROOT_KEY_PREFIX + this.userUuid;
        }
    }

    public record GetResponse(
        Long userId,
        String userStatus
    ) {
    }
}
