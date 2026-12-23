package com.nova.anonymousplanet.system.dto.v1;

import com.nova.anonymousplanet.core.constant.BaseEnum;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import io.swagger.v3.oas.annotations.media.Schema;




/**
 * 공통 코드 응답을 관리하는 최상위 클래스
 */

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.dto.v1
 * fileName : CodeResponse
 * author : Jinhong Min
 * date : 2026-01-07
 * description : Enum 코드 반환
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-01-07      Jinhong Min      최초 생성
 * 2026-12-23      Jinhong Min      시스템 코드 이름을 요청 언어로 내보내도록 변경
 * ==============================================
 */
public record CodeResponse() {

    /**
     * 코드 그룹 전체의 정보를 담는 Record (타이틀과 하위 리스트 포함)
     */
    public record CommonCodeResponse(
            @Schema(description = "코드 그룹 이름", example = "성별")
            String title,
            @Schema(description = "하위 코드 목록")
            List<EnumCodeResponse> children
    ) {
        /**
         * CommonCodeResponse 생성을 위한 create 함수 (지침 반영)
         */
        public static CommonCodeResponse create(String title, List<EnumCodeResponse> children) {
            return new CommonCodeResponse(
                    title,
                    children != null ? children : new ArrayList<>()
            );
        }
    }

    @Schema(description = "시스템 코드 한 종류")
    public record EnumCodeResponse<T>(
            @Schema(description = "요청 언어로 된 코드 종류 이름", example = "성별")
            String title,
            @Schema(description = "코드 목록")
            List<EnumCode<T>> codes
    ) {
        /**
         * @param title        요청 언어로 된 코드 종류 이름
         * @param descResolver 코드 하나의 이름을 요청 언어로 찾는 함수
         */
        public static <T> EnumCodeResponse<T> of(String title, BaseEnum<T>[] enums, Function<BaseEnum<T>, String> descResolver) {
            return new EnumCodeResponse<>(title, Arrays.stream(enums)
                    .map(baseEnum -> EnumCode.of(baseEnum, descResolver.apply(baseEnum)))
                    .toList());
        }

    }


    @Schema(description = "시스템 코드 한 개")
    private record EnumCode<T>(
            @Schema(description = "Enum 상수 이름", example = "MALE")
            String name,
            @Schema(description = "코드 값. 요청·응답에서는 이 값을 쓴다", example = "M")
            T code,
            @Schema(description = "화면에 보여 줄 이름. 요청 언어로 나간다", example = "남성")
            String desc
    ) {
        public static <T> EnumCode<T> of(BaseEnum<T> baseEnum, String desc) {
            return new EnumCode<>(baseEnum.getName(), baseEnum.getCode(), desc);
        }
    }
}