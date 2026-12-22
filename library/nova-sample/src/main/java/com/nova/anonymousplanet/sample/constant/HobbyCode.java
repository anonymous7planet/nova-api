package com.nova.anonymousplanet.sample.constant;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.core.util.EnumUtils;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.sample.constant
 * fileName : HobbyCode
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 관심사 코드 (예시 도메인, 맞선 프로필). DB에는 code 값(20자 이내)으로 저장한다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum HobbyCode implements BaseEnum<String> {

    EXERCISE("EXERCISE", "운동"),
    TRAVEL("TRAVEL", "여행"),
    READING("READING", "독서"),
    MOVIE("MOVIE", "영화"),
    MUSIC("MUSIC", "음악"),
    COOKING("COOKING", "요리"),
    CAFE("CAFE", "카페"),
    GAME("GAME", "게임"),
    PHOTO("PHOTO", "사진"),
    HIKING("HIKING", "등산"),
    ART("ART", "전시·미술"),
    PET("PET", "반려동물"),
    DRIVE("DRIVE", "드라이브"),
    WINE("WINE", "와인"),
    VOLUNTEER("VOLUNTEER", "봉사")
    ;

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static HobbyCode fromCode(String code) {
        return EnumUtils.fromCode(HobbyCode.class, code);
    }
}
