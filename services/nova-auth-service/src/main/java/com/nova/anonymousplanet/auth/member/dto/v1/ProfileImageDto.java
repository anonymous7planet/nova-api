package com.nova.anonymousplanet.auth.member.dto.v1;

import com.nova.anonymousplanet.auth.member.entity.UserProfileImageEntity;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.dto.v1
 * fileName : ProfileImageDto
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 프로필 사진 응답 DTO (예시 도메인)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
public record ProfileImageDto() {

    /** 사진 보기 주소의 앞부분 (게이트웨이 주소 기준) */
    public static final String VIEW_PATH_PREFIX = "/api/auth/v1/members/";

    @Schema(description = "프로필 사진")
    public record ImageResponse(
            @Schema(description = "사진 ID", example = "12")
            Long imageId,
            @Schema(description = "노출 순서 (1부터)", example = "1")
            Integer sortOrder,
            @Schema(description = "대표 사진 여부 (첫 장이 대표)", example = "Y")
            YesNoCode isMain,
            @Schema(description = "사진 보기 주소. 로그인 토큰을 함께 보내야 한다 (img 태그 대신 fetch 로 받아 표시)",
                    example = "/api/auth/v1/members/0f8c.../profile-images/5b1e....jpg")
            String url
    ) {
        /** 저장 키(회원uuid/파일이름.jpg) → 보기 주소 */
        public static ImageResponse from(UserProfileImageEntity image) {
            String key = image.getImageUrl();
            int slash = key.indexOf('/');
            String url = VIEW_PATH_PREFIX + key.substring(0, slash) + "/profile-images/" + key.substring(slash + 1);
            return new ImageResponse(image.getId(), image.getSortOrder(), image.getIsMain(), url);
        }
    }
}
