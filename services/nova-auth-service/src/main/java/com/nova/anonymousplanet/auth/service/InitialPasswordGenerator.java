package com.nova.anonymousplanet.auth.service;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : InitialPasswordGenerator
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 초기 비밀번호 만들기. 비밀번호 규칙(대·소문자, 숫자, 특수문자)을 항상 지키고, 헷갈리는 글자(0·O·1·l·I)는 뺀다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
final class InitialPasswordGenerator {

    private static final int LENGTH = 14;
    private static final List<String> REQUIRED = List.of("ABCDEFGHJKLMNPQRSTUVWXYZ", "abcdefghijkmnpqrstuvwxyz", "23456789", "!@#$%^&*");
    private static final String ALL = String.join("", REQUIRED);
    private static final SecureRandom RANDOM = new SecureRandom();

    private InitialPasswordGenerator() {
    }

    static String generate() {
        List<Character> chars = new ArrayList<>(LENGTH);
        REQUIRED.forEach(group -> chars.add(pick(group)));
        while (chars.size() < LENGTH) {
            chars.add(pick(ALL));
        }
        Collections.shuffle(chars, RANDOM); // 종류별 글자의 자리를 알 수 없게 섞는다
        return chars.stream().map(String::valueOf).collect(Collectors.joining());
    }

    private static char pick(String source) {
        return source.charAt(RANDOM.nextInt(source.length()));
    }
}
