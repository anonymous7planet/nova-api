package com.nova.anonymousplanet.auth.dto.v1;

import com.nova.anonymousplanet.auth.entity.AdminActivityLogEntity;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.model.activity.ActivityChange;
import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.dto.v1
 * fileName : AdminActivityDto
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 활동 기록 조회 DTO
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
public record AdminActivityDto() {

    @Schema(description = "활동 기록 조회 조건")
    public record SearchRequest(
            @Schema(description = "관리자 아이디 (정확히 같은 것)", example = "planet02")
            @Size(max = 20)
            String loginId,
            @Schema(description = "한 일 코드", example = "MEMBER_SUSPEND")
            @Size(max = 50)
            String action,
            @Schema(description = "대상 (회원 uuid, 관리자 아이디, 공통 코드 ID)", example = "0f8fad5b-d9cb-469f-a165-70867728950e")
            @Size(max = 40)
            String target,
            @Schema(description = "시작 날짜 (포함)", example = "2026-12-01")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,
            @Schema(description = "끝 날짜 (포함)", example = "2026-12-31")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to,
            @Schema(description = "대상 회원의 닉네임 (일부만 입력해도 된다)", example = "별빛")
            @Size(max = 20, message = "{violation.nicknameKeyword.size}")
            String nickname,
            @Schema(description = "대상 회원의 이름 (전체가 정확히 같아야 한다)", example = "홍길동")
            @Size(max = 50, message = "{violation.nameKeyword.size}")
            String name,
            @Schema(description = "페이지 번호 (0부터)", example = "0", defaultValue = "0")
            @Min(value = 0, message = "{violation.page.min}")
            Integer page,
            @Schema(description = "한 페이지의 개수 (1~100)", example = "20", defaultValue = "20")
            @Min(value = 1, message = "{violation.pageSize.range}")
            @Max(value = 100, message = "{violation.pageSize.range}")
            Integer size
    ) {
        public SearchRequest {
            page = page == null ? 0 : page;
            size = size == null ? 20 : size;
        }

        public SearchQuery toQuery() {
            return new SearchQuery(loginId, action, target, from, to, nickname, name);
        }
    }

    @Schema(description = "활동 기록 CSV 다운로드 조건")
    public record ExportRequest(
            @Schema(description = "관리자 아이디 (정확히 같은 것)", example = "planet02")
            @Size(max = 20)
            String loginId,
            @Schema(description = "한 일 코드", example = "MEMBER_SUSPEND")
            @Size(max = 50)
            String action,
            @Schema(description = "대상 (회원 uuid, 관리자 아이디, 공통 코드 ID)", example = "0f8fad5b-d9cb-469f-a165-70867728950e")
            @Size(max = 40)
            String target,
            @Schema(description = "시작 날짜 (포함)", example = "2026-12-01")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate from,
            @Schema(description = "끝 날짜 (포함)", example = "2026-12-31")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate to,
            @Schema(description = "대상 회원의 닉네임 (일부만 입력해도 된다)", example = "별빛")
            @Size(max = 20, message = "{violation.nicknameKeyword.size}")
            String nickname,
            @Schema(description = "대상 회원의 이름 (전체가 정확히 같아야 한다)", example = "홍길동")
            @Size(max = 50, message = "{violation.nameKeyword.size}")
            String name
    ) {
        public SearchQuery toQuery() {
            return new SearchQuery(loginId, action, target, from, to, nickname, name);
        }
    }

    /** 조회 조건 (모두 선택). 빈 값은 조건 없음으로 보고, 관리자 아이디는 소문자로 맞춘다 */
    public record SearchQuery(String loginId, String action, String target, LocalDate from, LocalDate to, String nickname, String name) {

        public SearchQuery(String loginId, String action, String target, LocalDate from, LocalDate to) {
            this(loginId, action, target, from, to, null, null);
        }

        public SearchQuery {
            nickname = blankToNull(nickname);
            name = blankToNull(name);
            loginId = blankToNull(loginId);
            loginId = loginId == null ? null : loginId.toLowerCase(Locale.ROOT);
            action = blankToNull(action);
            target = blankToNull(target);
        }

        private static String blankToNull(String value) {
            return value == null || value.isBlank() ? null : value.trim();
        }
    }

    @Schema(description = "바꾸기 전/후 값")
    public record ChangeResponse(
            @Schema(description = "바뀐 항목", example = "상태")
            String field,
            @Schema(description = "바꾸기 전 (새로 만든 것이면 null)", example = "정상 이용 중")
            String before,
            @Schema(description = "바꾼 후", example = "이용 정지")
            String after
    ) {
        static ChangeResponse from(ActivityChange change) {
            return new ChangeResponse(change.field(), change.before(), change.after());
        }
    }

    @Schema(description = "관리자 활동 기록 한 줄")
    public record ActivityResponse(
            @Schema(description = "기록 번호", example = "1")
            Long id,
            @Schema(description = "일시", example = "2026-12-24T14:03:00")
            LocalDateTime occurredAt,
            @Schema(description = "관리자 아이디. 로그인 실패면 입력한 아이디", example = "planet01")
            String loginId,
            @Schema(description = "관리자 uuid. 없는 아이디로 로그인을 시도하면 null", example = "0f8fad5b-d9cb-469f-a165-70867728950e")
            String userUuid,
            @Schema(description = "그때의 권한", example = "ROLE_ADMIN")
            UserRoleCode role,
            @Schema(description = "한 일 코드", example = "MEMBER_SUSPEND")
            String action,
            @Schema(description = "한 일 이름", example = "회원 정지")
            String actionName,
            @Schema(description = "대상 (회원 uuid, 관리자 아이디, 공통 코드 ID)", example = "0f8fad5b-d9cb-469f-a165-70867728950e")
            String target,
            @Schema(description = "사유", example = "욕설 신고 3회 접수")
            String reason,
            @Schema(description = "바꾸기 전/후 값. 바꾼 것이 없거나 실패했으면 빈 배열")
            List<ChangeResponse> changes,
            @Schema(description = "성공 여부", example = "true")
            boolean success,
            @Schema(description = "응답 상태", example = "200")
            int httpStatus,
            @Schema(description = "실패했을 때의 오류 코드", example = "COMMON-403-00")
            String errorCode,
            @Schema(description = "HTTP 메서드", example = "POST")
            String method,
            @Schema(description = "서비스 안의 주소 (조회 조건은 남기지 않는다)", example = "/v1/admin/members/0f8fad5b-d9cb-469f-a165-70867728950e/suspend")
            String path,
            @Schema(description = "접속 IP", example = "203.0.113.10")
            String ipAddress
    ) {
        public static ActivityResponse from(AdminActivityLogEntity log) {
            return new ActivityResponse(log.getId(), log.getOccurredAt(), log.getAdminLoginId(), log.getAdminUuid(), log.getAdminRole(),
                    log.getAction(), log.getActionName(), log.getTarget(), log.getReason(), log.getChanges().stream().map(ChangeResponse::from).toList(), log.getHttpStatus() < 400, log.getHttpStatus(),
                    log.getErrorCode(), log.getHttpMethod(), log.getPath(), log.getIpAddress());
        }
    }
}
