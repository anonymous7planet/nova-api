package com.nova.anonymousplanet.auth.activity;

import com.nova.anonymousplanet.auth.dto.v1.AdminActivityDto;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.activity
 * fileName : ActivityCsv
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 활동 기록을 CSV 파일로 만든다 (엑셀에서 한글이 깨지지 않게 BOM 을 붙인다)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class ActivityCsv {

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final List<String> HEADER = List.of("번호", "일시", "관리자 아이디", "권한", "한 일", "코드", "대상", "사유", "바꾸기 전/후", "결과", "응답 상태", "오류 코드", "IP", "주소");

    public static byte[] write(List<AdminActivityDto.ActivityResponse> logs) {
        StringBuilder csv = new StringBuilder("\uFEFF");
        line(csv, HEADER.stream());
        logs.forEach(log -> line(csv, Stream.of(
                log.id(), log.occurredAt().format(TIME), log.loginId(), log.role() == null ? null : log.role().getCode(), log.actionName(), log.action(),
                log.target(), log.reason(), changes(log.changes()), log.success() ? "성공" : "실패", log.httpStatus(), log.errorCode(), log.ipAddress(),
                log.method() + " " + log.path())));
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static String changes(List<AdminActivityDto.ChangeResponse> changes) {
        return changes.stream()
                .map(change -> change.field() + ": " + (change.before() == null ? "없음" : change.before()) + " → " + change.after())
                .collect(Collectors.joining(", "));
    }

    private static void line(StringBuilder csv, Stream<?> cells) {
        // Stream.of 의 null 칸은 빈칸으로 쓴다
        csv.append(cells.map(ActivityCsv::cell).collect(Collectors.joining(","))).append("\r\n");
    }

    /** 사유 등에 적힌 = + - @ 를 엑셀이 수식으로 실행하지 않게 앞에 작은따옴표를 붙인다 */
    private static String cell(Object value) {
        String text = value == null ? "" : value.toString();
        if (!text.isEmpty() && "=+-@\t\r\n".indexOf(text.charAt(0)) >= 0) {
            text = "'" + text;
        }
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }
}
