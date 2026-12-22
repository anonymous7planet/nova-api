package com.nova.anonymousplanet.auth.member.image;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.image
 * fileName : ProfileImageProperties
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 프로필 사진 설정 (nova.storage.profile-image.*). 저장 폴더, 긴 변 최대 픽셀, JPEG 품질
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
@ConfigurationProperties(prefix = "nova.storage.profile-image")
public record ProfileImageProperties(
        /* 저장 폴더 (로컬 디스크) */
        @DefaultValue("./data/profile-images") String dir,
        /* 긴 변을 이 픽셀까지 줄인다 */
        @DefaultValue("1280") int maxSide,
        /* JPEG 품질 (0.0~1.0) */
        @DefaultValue("0.8") float quality
) {
    public ProfileImageProperties {
        if (maxSide < 100) {
            throw new IllegalArgumentException("nova.storage.profile-image.max-side 는 100 이상이어야 합니다: " + maxSide);
        }
        if (quality <= 0 || quality > 1) {
            throw new IllegalArgumentException("nova.storage.profile-image.quality 는 0 초과 1 이하여야 합니다: " + quality);
        }
    }
}
