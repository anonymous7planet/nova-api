package com.nova.anonymousplanet.core.util;

import java.util.stream.Collectors;
import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.springframework.util.StringUtils;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.util
 * fileName : MaskingUtils
 * author : Jinhong Min
 * date : 2026-02-25
 * description :
 * Project Nova: 공통 마스킹 유틸리티
 * 민감 정보(개인정보)를 로그 출력이나 화면 표시용으로 변환합니다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-02-25      Jinhong Min      최초 생성
 * 2026-12-15      Jinhong Min      형식이 다른 값이 가려지지 않던 문제 수정, 짧은 이메일 ID·한 글자 이름도 가림
 * ==============================================
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public class MaskingUtils {

    private static final String MASK = "****";

    // 휴대폰 번호 패턴 (가운데 국번 3~4자리 추출용)
    private static final Pattern PHONE_PATTERN = Pattern.compile("^(\\d{2,3})[-. ]?(\\d{3,4})[-. ]?(\\d{4})$");

    // 이메일 패턴 (ID와 도메인 분리용)
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^([^@]+)@([^@]+)$");

    /**
     * 휴대폰 번호 마스킹 (가운데 4자리)
     * 예: 010-1234-5678 -> 010-****-5678
     */
    public static String phone(String phone) {
        if (!StringUtils.hasText(phone)) return "";

        Matcher matcher = PHONE_PATTERN.matcher(phone);
        if (matcher.matches()) {
            String group1 = matcher.group(1); // 010
            String group3 = matcher.group(3); // 5678
            return String.format("%s-****-%s", group1, group3);
        }

        // 패턴이 맞지 않으면(국가번호 등) 뒤 4자리만 남기고, 너무 짧으면 모두 가린다
        String digits = phone.replaceAll("\\D", "");
        return digits.length() >= 8 ? MASK + digits.substring(digits.length() - 4) : MASK;
    }

    /**
     * 성명 마스킹 (이름 중간 글자)
     * 예: 홍길동 -> 홍*동, 남궁민수 -> 남**수
     */
    public static String name(String name) {
        if (!StringUtils.hasText(name)) return "";

        // 띄어쓰기가 있으면 단어마다 첫 글자만 보인다 (J*** S****)
        String[] words = name.trim().split("\\s+");
        if (words.length > 1) {
            return Arrays.stream(words).map(word -> word.charAt(0) + "*".repeat(word.length() - 1)).collect(Collectors.joining(" "));
        }

        int length = name.length();
        if (length == 1) return "*";
        if (length == 2) return name.charAt(0) + "*";

        // 중간 글자 전체 마스킹
        String start = name.substring(0, 1);
        String end = name.substring(length - 1);
        String middle = "*".repeat(length - 2);

        return start + middle + end;
    }

    /**
     * 이메일 마스킹 (ID 앞 2글자 제외 마스킹, ID가 2글자 이하면 첫 글자만 남김)
     * 이메일 형식이 아니면 모두 가린다.
     * 예: gemini@google.com -> ge****@google.com
     */
    public static String email(String email) {
        if (!StringUtils.hasText(email)) return "";

        Matcher matcher = EMAIL_PATTERN.matcher(email);
        if (matcher.matches()) {
            String id = matcher.group(1);
            String domain = matcher.group(2);

            if (id.length() <= 2) {
                return (id.length() == 2 ? id.substring(0, 1) : "") + MASK + "@" + domain;
            }
            return id.substring(0, 2) + MASK + "@" + domain;
        }
        return MASK;
    }
}