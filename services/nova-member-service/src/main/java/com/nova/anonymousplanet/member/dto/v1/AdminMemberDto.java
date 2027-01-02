package com.nova.anonymousplanet.member.dto.v1;

import com.nova.anonymousplanet.member.constant.MemberSortCode;
import com.nova.anonymousplanet.member.constant.MemberTypeCode;
import com.nova.anonymousplanet.member.constant.SignupApprovalCode;
import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import com.nova.anonymousplanet.security.activity.ActivityReason;
import com.nova.anonymousplanet.security.xss.PlainTextSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonSerialize;

import lombok.Builder;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.dto.v1
 * fileName : AdminMemberDto
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 회원 관리 요청·응답. 실명·이메일·휴대폰은 항상 가려서 내보낸다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
public record AdminMemberDto() {

    @Schema(description = "회원 목록 조건")
    public record SearchRequest(
            @Schema(description = "닉네임 (일부만 입력해도 된다)", example = "별빛")
            @Size(max = 20, message = "{violation.nicknameKeyword.size}")
            String nickname,
            @Schema(description = "상태 코드 (PENDING, NORMAL, SUSPENDED, WITHDRAWN)", example = "NORMAL")
            UserStatusCode status,
            @Schema(description = "성별 코드", example = "M")
            GenderCode gender,
            @Schema(description = "이용 서비스 코드. DATE(소개팅)와 MATCH(맞선)는 켠 회원만", example = "DATE")
            ServiceModeCode serviceMode,
            @Schema(description = "회원 구분 코드. GENERAL(일반회원: 소개팅/맞선을 켜지 않은 회원), DATE(소개팅 회원), MATCH(맞선 회원, 관리자 이상). 가입 승인을 기다리는 회원은 어느 구분에도 나오지 않는다", example = "GENERAL")
            MemberTypeCode memberType,
            @Schema(description = "가입 승인 상태 코드 (WAITING, REJECTED, APPROVED)", example = "WAITING")
            SignupApprovalCode approval,
            @Schema(description = "가입일 시작 (포함)", example = "2026-12-01")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate joinedFrom,
            @Schema(description = "가입일 끝 (포함)", example = "2026-12-31")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate joinedTo,
            @Schema(description = "만 나이 시작 (포함)", example = "24")
            @Min(value = 0, message = "{violation.member.age.range}")
            @Max(value = 120, message = "{violation.member.age.range}")
            Integer minAge,
            @Schema(description = "만 나이 끝 (포함)", example = "30")
            @Min(value = 0, message = "{violation.member.age.range}")
            @Max(value = 120, message = "{violation.member.age.range}")
            Integer maxAge,
            @Schema(description = "사는 시/도. 가입할 때 보내는 city 와 같은 값이어야 한다", example = "서울")
            @Size(max = 50, message = "{violation.city.size}")
            String city,
            @Schema(description = "신고받은 적이 있는지 (true: 1번 이상, false: 없음)", example = "true")
            Boolean reported,
            @Schema(description = "마지막 로그인 날짜 시작 (포함)", example = "2026-12-01")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate lastLoginFrom,
            @Schema(description = "마지막 로그인 날짜 끝 (포함)", example = "2026-12-31")
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate lastLoginTo,
            @Schema(description = "이 날수 이상 접속하지 않은 회원 (화면은 5, 7, 23, 30)", example = "23")
            @Min(value = 1, message = "{violation.member.inactiveDays.range}")
            @Max(value = 365, message = "{violation.member.inactiveDays.range}")
            Integer inactiveDays,
            @Schema(description = "휴면 여부 (true: 휴면만, false: 휴면 아닌 회원만)", example = "false")
            Boolean dormant,
            @Schema(description = "정렬 (JOINED: 최근 가입 순, LAST_LOGIN: 최근 로그인 순, REPORT_COUNT: 신고 많은 순)", example = "JOINED", defaultValue = "JOINED")
            MemberSortCode sort,
            @Schema(description = "페이지 번호 (0부터)", example = "0", defaultValue = "0")
            @Min(value = 0, message = "{violation.page.min}")
            Integer page,
            @Schema(description = "한 페이지의 개수 (1~100)", example = "20", defaultValue = "20")
            @Min(value = 1, message = "{violation.pageSize.range}")
            @Max(value = 100, message = "{violation.pageSize.range}")
            Integer size,
            @Schema(description = "이름 (전체가 정확히 같아야 한다)", example = "홍길동")
            @Size(max = 50, message = "{violation.nameKeyword.size}")
            String name
    ) {
        public SearchRequest {
            city = city == null || city.isBlank() ? null : city.trim();
            sort = sort == null ? MemberSortCode.JOINED : sort;
            page = page == null ? 0 : page;
            size = size == null ? 20 : size;
        }

        /** 맞선 회원만 찾는 조건인지. 관리자 이상만 쓸 수 있다 */
        @Schema(hidden = true)
        public boolean isMatchOnly() {
            return memberType == MemberTypeCode.MATCH || serviceMode == ServiceModeCode.MATCH;
        }

        /**
         * @param today    나이를 계산할 오늘 날짜
         * @param cityHash 시/도의 검색용 해시
         */
        public SearchQuery toQuery(LocalDate today, String cityHash) {
            return SearchQuery.builder().nickname(nickname).status(status).gender(gender).serviceMode(serviceMode).memberType(memberType).approval(approval)
                    .joinedFrom(joinedFrom).joinedTo(joinedTo)
                    .bornAfter(maxAge == null ? null : today.minusYears(maxAge + 1L))
                    .bornUntil(minAge == null ? null : today.minusYears(minAge))
                    .cityHash(cityHash).reported(reported).lastLoginFrom(lastLoginFrom).lastLoginTo(lastLoginTo)
                    .accessedBefore(inactiveDays == null ? null : today.minusDays(inactiveDays - 1L)).dormant(dormant)
                    .build();
        }
    }

    /**
     * 목록 조건. null 이면 그 조건을 쓰지 않는다
     *
     * @param bornAfter 이 날짜보다 뒤에 태어난 회원 (그날은 빼고)
     * @param bornUntil 이 날짜까지 태어난 회원 (그날 포함)
     * @param accessedBefore 마지막 접속이 이 날짜보다 앞인 회원 (그날은 빼고)
     */
    @Builder
    public record SearchQuery(String nickname, UserStatusCode status, GenderCode gender, ServiceModeCode serviceMode, MemberTypeCode memberType,
                              SignupApprovalCode approval, LocalDate joinedFrom, LocalDate joinedTo,
                              LocalDate bornAfter, LocalDate bornUntil, String cityHash, Boolean reported,
                              LocalDate lastLoginFrom, LocalDate lastLoginTo, LocalDate accessedBefore, Boolean dormant) {
    }

    @Schema(description = "이메일·휴대폰으로 회원 찾기 요청")
    public record ContactSearchRequest(
            @NotBlank(message = "{violation.contact.required}")
            @Size(max = 100, message = "{violation.contact.size}")
            @Schema(description = "이메일 또는 휴대폰 번호 전체 (일부만으로는 찾을 수 없다)", example = "user@example.com", requiredMode = Schema.RequiredMode.REQUIRED)
            String contact
    ) {
    }

    @Schema(description = "모드 끝내기 요청")
    public record EndModeRequest(
            @NotBlank(message = "{violation.suspendReason.required}")
            @Size(max = 200, message = "{violation.suspendReason.size}")
            @Schema(description = "이유 (최대 200자). 활동 기록에 남고 회원에게는 보이지 않는다", example = "소개팅 목적에 맞지 않는 이용", requiredMode = Schema.RequiredMode.REQUIRED)
            String reason
    ) implements com.nova.anonymousplanet.security.activity.ActivityReason {
    }

    @Schema(description = "회원 정지 요청")
    public record SuspendRequest(
            @NotBlank(message = "{violation.suspendReason.required}")
            @Size(max = 200, message = "{violation.suspendReason.size}")
            @Schema(description = "정지 사유 (최대 200자). 관리자 화면에만 보이고 회원에게는 보이지 않는다", example = "욕설 신고 3회 접수", requiredMode = Schema.RequiredMode.REQUIRED)
            String reason
    ) implements ActivityReason {
    }

    @Schema(description = "회원 목록의 한 줄")
    public record MemberSummary(
            @Schema(description = "회원 UUID", example = "0f8fad5b-d9cb-469f-a165-70867728950e") String userUuid,
            @Schema(description = "닉네임", example = "별빛여행자") String nickname,
            @Schema(description = "가린 이름", example = "홍*동") String name,
            @Schema(description = "상태 코드 (PENDING, NORMAL, SUSPENDED, WITHDRAWN)", example = "NORMAL") UserStatusCode status,
            @Schema(description = "이용 서비스 코드 (NONE: 가입 승인 전, DATE: 소개팅, MATCH: 맞선). 소개팅/맞선을 켜지 않은 회원은 null", example = "DATE") ServiceModeCode serviceMode,
            @Schema(description = "성별 코드", example = "M") GenderCode gender,
            @Schema(description = "생년월일", example = "1990-01-01") LocalDate birthDate,
            @Schema(description = "가입 일시", example = "2026-12-24T09:00:00") LocalDateTime joinedAt,
            @Schema(description = "마지막 로그인 일시 (1시간 단위로 갱신)", example = "2026-12-24T10:00:00") LocalDateTime lastLoginAt,
            @Schema(description = "마지막 접속 일시 (자동 로그인 포함, 하루 한 번 갱신)", example = "2026-12-24T10:00:00") LocalDateTime lastAccessAt,
            @Schema(description = "휴면이 된 일시. 휴면이 아니면 null. 로그인하면 풀린다", example = "2027-01-25T10:00:00") LocalDateTime dormantAt,
            @Schema(description = "누적 신고 횟수", example = "0") Integer reportCount,
            @Schema(description = "가입 승인 상태 코드 (WAITING, REJECTED, APPROVED)", example = "APPROVED") SignupApprovalCode approval,
            @Schema(description = "소개 상태 (RECEIVING: 받는 중, INACTIVE: 7일 이상 접속하지 않아 제외, INCOMPLETE: 필수 항목이 모자라 제외). 소개팅/맞선을 켠 정상 회원만, 그 밖에는 null", example = "RECEIVING") IntroductionState introductionState,
            @Schema(description = "받은 소개팅·맞선 친구 요청의 수락률 (%). 답을 기다리는 요청은 뺀다. 받은 요청이 없거나 소개팅/맞선을 켜지 않았으면 null", example = "40") Integer acceptRate
    ) {
    }

    public enum IntroductionState { RECEIVING, INACTIVE, INCOMPLETE }

    @Schema(description = "회원 상세")
    public record MemberDetail(
            @Schema(description = "목록과 같은 기본 정보") MemberSummary summary,
            @Schema(description = "정지 사유. 정지 중일 때만 있다", example = "욕설 신고 3회 접수") String suspendedReason,
            @Schema(description = "정지 일시. 정지 중일 때만 있다", example = "2026-12-24T11:00:00") LocalDateTime suspendedAt,
            @Schema(description = "정지가 끝나는 일시. 정지 중이 아니거나 기간이 없는 정지면 null", example = "2027-01-09 10:00:00") LocalDateTime suspendedUntil,
            @Schema(description = "탈퇴 일시. 탈퇴한 회원만 있다", example = "2026-12-24T12:00:00") LocalDateTime withdrawnAt,
            @Schema(description = "탈퇴 뒤 개인정보를 지운 일시. 값이 있으면 이름·연락처·프로필·사진이 없고 키는 0이다", example = "2027-06-25 04:50:00") LocalDateTime purgedAt,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "가입 반려 사유. 반려 중일 때만 있다. 글자로만 보여 준다", example = "얼굴이 보이는 사진으로 바꿔 주세요") String rejectedReason,
            @Schema(description = "가입 반려 일시. 반려 중일 때만 있다", example = "2026-12-26 10:00:00") LocalDateTime rejectedAt,
            @Schema(description = "계정·프로필·관심사·자기소개. account 의 이름·이메일·휴대폰은 가린 값이다") MemberProfileDto.MyInfoResponse info,
            @Schema(description = "프로필 사진 (노출 순서)") List<ProfileImageDto.ImageResponse> images
    ) {
    }

    @Schema(name = "MemberStatusChange", description = "상태가 바뀐 기록")
    public record StatusChangeResponse(
            @Schema(description = "바뀐 일시") LocalDateTime changedAt,
            @Schema(description = "이전 상태. 가입이면 null") UserStatusCode from,
            @Schema(description = "바뀐 상태") UserStatusCode to,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "관리자가 적은 사유. 글자로만 보여 준다") String reason,
            @Schema(description = "처리한 관리자 아이디. 본인·자동이면 null", example = "manager01") String actorLoginId
    ) {
    }

    @Schema(name = "MemberNameRequest", description = "이름 보기 요청")
    public record NameRequest(
            @NotBlank(message = "{violation.memberName.reason.required}")
            @Size(max = 200, message = "{violation.memberName.reason.size}")
            @Schema(description = "이유 (활동 기록에 남는다)", example = "본인 확인 문의") String reason
    ) implements ActivityReason {
    }

    @Schema(name = "MemberNameResponse")
    public record NameResponse(
            @Schema(description = "이름. 개인정보를 지운 회원이면 null", example = "홍길동") String name
    ) {
        @Override
        public String toString() {
            return "NameResponse[***]";
        }
    }

    @Schema(name = "MemberAccessDay", description = "접속한 날짜")
    public record AccessDayResponse(
            @Schema(description = "날짜") LocalDate date,
            @Schema(description = "그날 로그인한 횟수") long count,
            @Schema(description = "그날 마지막 로그인 일시") LocalDateTime lastAt
    ) {
    }

    @Schema(name = "MemberAccessLog", description = "접속 기록")
    public record AccessLogResponse(
            @Schema(description = "로그인 일시") LocalDateTime loggedAt,
            @JsonSerialize(using = PlainTextSerializer.class) @Schema(description = "기기 ID") String deviceId,
            @JsonSerialize(using = PlainTextSerializer.class) @Schema(description = "기기 종류", example = "ANDROID") String deviceType,
            @JsonSerialize(using = PlainTextSerializer.class) @Schema(description = "앱 버전", example = "1.0.0") String appVersion,
            @Schema(description = "접속 IP. 매니저에게는 null") String ipAddress
    ) {
    }

    @Schema(name = "MemberAccessDayRequest")
    public record AccessDayRequest(
            @Schema(description = "페이지 번호 (0부터)", example = "0", defaultValue = "0")
            @Min(value = 0, message = "{violation.page.min}") Integer page,
            @Schema(description = "한 페이지의 날짜 수 (1~100)", example = "5", defaultValue = "5")
            @Min(value = 1, message = "{violation.pageSize.range}") @Max(value = 100, message = "{violation.pageSize.range}") Integer size
    ) {
        public AccessDayRequest {
            page = page == null ? 0 : page;
            size = size == null ? 5 : size;
        }
    }
}
