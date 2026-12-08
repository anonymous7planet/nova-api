package com.nova.anonymousplanet.auth.dto.v1;

import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.dto.v1
 * fileName : RefreshTokenStoreDto
 * author : Jinhong Min
 * date : 2025-04-22
 * description : 리프레시 토큰 세션(Redis) 저장소 요청·응답 DTO
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-04-22      Jinhong Min      최초 생성
 * 2026-12-08      Jinhong Min      Redis Key 접두사를 한 곳으로 모음, 사용하지 않는 ValidateRequest.getKey 제거
 * ==============================================
 */
public record RefreshTokenStoreDto() {

    // Redis Key 접두사: refresh:{userUuid}
    private static final String ROOT_KEY_PREFIX = "refresh:";

    private static String rootKey(String userUuid) {
        return ROOT_KEY_PREFIX + userUuid;
    }

    public record StoreRequest(
        Long userId,
        String userUuid,
        String deviceId,
        String refreshToken,
        UserRoleCode role,
        UserStatusCode userStatus,
        Long expirationSeconds
    ) {
        public String getRootKey() {
            return rootKey(this.userUuid);
        }

        // 💡 정적 팩토리 메서드: IssueRequest와 추가 필드를 받아 StoreRequest를 생성합니다.
        public static StoreRequest from(
            TokenDto.IssueRequest issueRequest,
            String refreshToken,
            Long expirationSeconds
        ) {
            return new StoreRequest(
                issueRequest.userId(),
                issueRequest.userUuid(),
                issueRequest.deviceId(),
                refreshToken,
                issueRequest.role(),
                issueRequest.userStatus(),
                expirationSeconds
            );
        }
    }

    public record GetRequest(
        String userUuid,
        String deviceId
    ) {
        public String getRootKey() {
            return rootKey(this.userUuid);
        }
    }

    public record GetResponse(
        String userUuid,
        String deviceId,
        Long userId,
        String refreshToken,
        UserRoleCode userRole,
        UserStatusCode userStatus
    ) {
    }

    public record ValidateRequest(
        String userUuid,
        String deviceId,
        String refreshToken
    ) {
        public static ValidateRequest from(String refreshToken, TokenDto.ReIssueRequest request){
            return new ValidateRequest(
                request.userUuid(),
                request.deviceId(),
                refreshToken
            );
        }
    }

    public record DeleteRequest (
        String userUuid,
        String deviceId
    ) {
        public String getRootKey() {
            return rootKey(this.userUuid);
        }
    }
}
