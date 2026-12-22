package com.nova.anonymousplanet.messaging.schema.email.template;

import java.util.List;
import java.util.Map;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.messaging.schema.email.template
 * fileName : EmailTemplate
 * author : Jinhong Min
 * date : 2026-12-15
 * description :
 * 보낼 수 있는 메일의 공통 규칙. 종류별로 Enum을 만들어 구현한다. (예: EventEmail, 예시 모듈 nova-sample의 MemberEmail)
 * 제목은 여기 두지 않는다. 템플릿 파일의 {@code <title>}이 메일 제목이 되므로, 파일만 바꾸면 제목도 바뀐다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-15      Jinhong Min      최초 생성
 * ==============================================
 */
public interface EmailTemplate {

    /**
     * 템플릿 파일 위치 (템플릿 폴더 기준, 확장자 제외). 예: "member/welcome" → member/welcome.html
     * 영문 소문자·숫자·하이픈만 쓴다.
     */
    String getPath();

    /** 메일 설명 (개발자용) */
    String getDescription();

    /** 꼭 넣어야 하는 값의 이름. 없으면 빈 목록 */
    List<String> getRequiredVariables();

    /**
     * 꼭 넣어야 하는 값이 빠졌으면 예외를 던진다. (Kafka로 보내기 전에 확인)
     */
    default void validate(Map<String, Object> variables) {
        List<String> missing = getRequiredVariables().stream()
                .filter(name -> variables == null || variables.get(name) == null)
                .toList();
        if (!missing.isEmpty()) {
            throw new IllegalArgumentException("메일 템플릿 " + getPath() + "에 필요한 값이 없습니다: " + missing);
        }
    }
}
