package com.nova.anonymousplanet.auth.member.dto.v1;

import com.nova.anonymousplanet.auth.member.constant.SurveyCategoryCode;
import com.nova.anonymousplanet.sample.constant.HobbyCode;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.dto.v1
 * fileName : RecommendationDto
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 회원 소개 응답. 실명·연락처·생년월일·구/군·학교·소득은 넣지 않는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
public record RecommendationDto() {

    @Schema(description = "소개된 회원 카드")
    public record CardResponse(
            @Schema(description = "회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e") String userUuid,
            @Schema(description = "닉네임", example = "별빛여행자") String nickname,
            @Schema(description = "만 나이", example = "31") Integer age,
            @Schema(description = "사는 시/도", example = "서울") String city,
            @Schema(description = "대표 사진. 없으면 null") ProfileImageDto.ImageResponse mainImage,
            @Schema(description = "나와 겹치는 관심사 코드", example = "[\"TRAVEL\"]") List<HobbyCode> commonHobbies,
            @Schema(description = "잘 맞는 정도 (0~100). 성사 확률이 아니다", example = "82") Integer score,
            @Schema(description = "맞선 설문에서 생각이 비슷한 분류 (최대 3개, 비슷한 것부터). 없으면 빈 목록", example = "[\"MONEY\"]") List<SurveyCategoryCode> similarCategories
    ) {
    }

    @Schema(description = "소개된 회원의 프로필")
    public record ProfileResponse(
            @Schema(description = "카드와 같은 기본 정보") CardResponse summary,
            @Schema(description = "사진 (노출 순서)") List<ProfileImageDto.ImageResponse> images,
            @Schema(description = "관심사 코드", example = "[\"TRAVEL\", \"MOVIE\"]") List<HobbyCode> hobbies,
            @Schema(description = "자기소개") List<MemberSignupDto.IntroductionRequest> introductions
    ) {
    }
}
