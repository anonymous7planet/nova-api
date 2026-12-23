package com.nova.anonymousplanet.core.util;

import java.util.regex.Pattern;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.util
 * fileName : RegexUtils
 * author : Jinhong Min
 * date : 2025-11-25
 * description : 자주 쓰는 형식 검사. 휴대폰·비밀번호 규칙(*_REGEX)은 회원가입 DTO의 @Pattern 도 함께 쓴다.
 * is* 메서드: 현재 사용하는 곳은 없다. 나중에 필요할 때 쓰도록 남겨 둔다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-11-25      Jinhong Min      최초 생성
 * 2026-12-15      Jinhong Min      휴대폰·비밀번호 규칙을 회원가입과 통일, 도메인이 잘못된 이메일 차단
 * ==============================================
 */
public final class RegexUtils {
    private RegexUtils() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated.");
    }

    /** 휴대폰 번호: 하이픈 없이 010·011·016~019 로 시작하는 10~11자리 */
    public static final String PHONE_REGEX = "^01(?:0|1|[6-9])\\d{3,4}\\d{4}$";

    /** 비밀번호: 8~25자, 영문 대문자·소문자·숫자·특수문자(!@#$%^&*)를 각각 포함 */
    public static final String PASSWORD_REGEX =
        "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[!@#$%^&*])[A-Za-z\\d!@#$%^&*]{8,25}$";

    /** 이메일 정규식 */
    private static final Pattern EMAIL_PATTERN =
        Pattern.compile("^[A-Za-z0-9+_.-]+@(?:[A-Za-z0-9-]+\\.)+[A-Za-z]{2,}$");

    private static final Pattern PHONE_PATTERN =
        Pattern.compile(PHONE_REGEX);

    /** 닉네임 (한글/영문/숫자, 2~12자) */
    private static final Pattern NICKNAME_PATTERN =
        Pattern.compile("^[가-힣a-zA-Z0-9]{2,12}$");

    /** 관리자 아이디 (영문으로 시작, 영문·숫자 4~20자). 대문자는 받아서 소문자로 바꿔 저장·조회한다 */
    public static final String ADMIN_ID_REGEX = "^[a-zA-Z][a-zA-Z0-9]{3,19}$";

    private static final Pattern ADMIN_ID_PATTERN =
        Pattern.compile(ADMIN_ID_REGEX);

    private static final Pattern PASSWORD_PATTERN =
        Pattern.compile(PASSWORD_REGEX);

    /** 숫자만 */
    private static final Pattern NUMBER_PATTERN =
        Pattern.compile("^[0-9]+$");

    /** 영문자만 */
    private static final Pattern ALPHA_PATTERN =
        Pattern.compile("^[A-Za-z]+$");


    // === Public Methods ===

    public static boolean isEmailFormat(String value) {
        return match(value, EMAIL_PATTERN);
    }

    public static boolean isPhone(String value) {
        return match(value, PHONE_PATTERN);
    }

    public static boolean isNickname(String value) {
        return match(value, NICKNAME_PATTERN);
    }

    public static boolean isAdminId(String value) {
        return match(value, ADMIN_ID_PATTERN);
    }

    public static boolean isValidPassword(String value) {
        return match(value, PASSWORD_PATTERN);
    }

    public static boolean isNumber(String value) {
        return match(value, NUMBER_PATTERN);
    }

    public static boolean isAlphabet(String value) {
        return match(value, ALPHA_PATTERN);
    }

    private static boolean match(String value, Pattern pattern) {
        if (value == null || value.isBlank()) return false;
        return pattern.matcher(value).matches();
    }

}
