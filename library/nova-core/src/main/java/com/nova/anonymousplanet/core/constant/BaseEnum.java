package com.nova.anonymousplanet.core.constant;

import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 코드 Enum 공통 인터페이스.
 * - getName: Enum 상수 이름 (예: MALE)
 * - getCode: 저장·전송에 쓰는 코드 값 (예: M). DB(BaseEnumConverter), JSON 요청(fromCode)·응답(@JsonValue) 모두 이 값을 쓴다.
 * - getDesc: 화면에 보여 줄 설명 (예: 남성)
 */
public interface BaseEnum<T> {

    String getName();

    @JsonValue
    T getCode();

    String getDesc();
}
