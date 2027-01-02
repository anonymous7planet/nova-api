package com.nova.anonymousplanet.member.dto.v1;

import com.nova.anonymousplanet.member.constant.ReportSourceCode;
import com.nova.anonymousplanet.member.constant.ReportReasonCode;
import com.nova.anonymousplanet.member.constant.ReportStatusCode;
import com.nova.anonymousplanet.member.entity.UserReportFileEntity;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.security.activity.ActivityReason;
import com.nova.anonymousplanet.security.xss.PlainTextSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.annotation.JsonSerialize;

import java.time.LocalDateTime;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.dto.v1
 * fileName : ReportDto
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 회원 신고 요청·응답
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
public record ReportDto() {

    @Schema(description = "회원 신고 요청 (multipart/form-data 의 항목). 증거 파일은 files 로 따로 보낸다")
    public record CreateRequest(
            @Schema(description = "신고할 회원의 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e")
            @NotBlank(message = "{violation.report.target.required}")
            @Size(max = 40, message = "{violation.report.target.size}")
            String reportedUserUuid,
            @Schema(description = "사유 (SPAM: 스팸·광고, ABUSE: 욕설·비속어, THREAT: 위협, SEXUAL_HARASSMENT: 성희롱, FAKE_PROFILE: 가짜 프로필, MONEY_SCAM: 금전 요구·사기, SOLICITATION: 영업·종교 권유, OTHER: 기타)", example = "ABUSE")
            @NotNull(message = "{violation.report.reason.required}")
            ReportReasonCode reasonCode,
            @Schema(description = "자세한 내용 (최대 1000자). 사유가 OTHER 면 필수", example = "채팅에서 계속 욕설을 합니다.")
            @Size(max = 1000, message = "{violation.report.description.size}")
            String description,
            @Schema(description = "증거 파일 1~5개. 개당 10MB 까지")
            List<MultipartFile> files
    ) {
        public CreateRequest {
            description = description == null || description.isBlank() ? null : description.trim();
        }
    }

    @Schema(description = "신고 1차 검토 요청")
    public record HandleRequest(
            @Schema(description = "true 면 위반으로 보고 2차 확인으로 넘김, false 면 기각하고 끝냄", example = "true")
            @NotNull(message = "{violation.report.accepted.required}")
            Boolean accepted,
            @Schema(description = "판단 근거 또는 기각 이유 (최대 1000자). 관리자 화면에만 보인다", example = "첨부한 대화 화면에서 욕설 3회 확인")
            @NotBlank(message = "{violation.report.memo.required}")
            @Size(max = 1000, message = "{violation.report.memo.size}")
            String memo,
            @Schema(description = "위반 항목. accepted 가 true 면 필수이고, 신고 사유와 달라도 된다", example = "ABUSE")
            ReportReasonCode violationCode,
            @Schema(description = "위반 점수 (1~3). 위반 항목이 OTHER 일 때만 필수이고, 나머지는 정해진 점수를 쓴다", example = "2")
            @Min(value = 1, message = "{violation.report.points.range}")
            @Max(value = 3, message = "{violation.report.points.range}")
            Integer points,
            @Schema(description = "같은 사건으로 먼저 확정한 신고 번호 (선택). 넣으면 확정해도 점수를 더하지 않는다", example = "1")
            Long sameIncidentReportId,
            @Schema(description = "신고 출처가 틀렸을 때 바로잡는 값 (FRIEND: 친구찾기, DATE: 소개팅, MATCH: 맞선). 이유는 memo 에 적는다. 비우면 그대로", example = "DATE")
            ReportSourceCode source
    ) implements ActivityReason {

        /** 활동 기록의 사유 칸에 남는다 */
        @Override
        public String reason() {
            return memo;
        }
    }

    @Schema(description = "신고 2차 확인 요청")
    public record ConfirmRequest(
            @Schema(description = "true 면 확정하고 제재, false 면 1차 검토로 돌려보냄", example = "true")
            @NotNull(message = "{violation.report.approved.required}")
            Boolean approved,
            @Schema(description = "확인 의견 또는 돌려보내는 이유 (최대 1000자)", example = "증거 확인함")
            @NotBlank(message = "{violation.report.memo.required}")
            @Size(max = 1000, message = "{violation.report.memo.size}")
            String memo,
            @Schema(description = "심각한 위반(위협·폭력, 성범죄, 실제 금전 피해 사기, 미성년자 관련). true 로 확정하면 바로 이용이 정지되고 최고관리자가 영구 정지를 결정한다", example = "false")
            Boolean serious
    ) implements ActivityReason {

        @Override
        public String reason() {
            return memo;
        }
    }

    @Schema(description = "신고 목록 조건")
    public record SearchRequest(
            @Schema(description = "처리 상태 (RECEIVED, REVIEWED, ACCEPTED, REJECTED)", example = "RECEIVED")
            ReportStatusCode status,
            @Schema(description = "사유 (SPAM, ABUSE, THREAT, SEXUAL_HARASSMENT, FAKE_PROFILE, MONEY_SCAM, SOLICITATION, OTHER)", example = "ABUSE")
            ReportReasonCode reasonCode,
            @Schema(description = "신고당한 회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e")
            @Size(max = 40)
            String reportedUserUuid,
            @Schema(description = "신고 출처 (FRIEND, DATE, MATCH)", example = "DATE")
            ReportSourceCode source,
            @Schema(description = "신고당한 회원의 닉네임 (일부만 입력해도 된다)", example = "별빛")
            @Size(max = 20, message = "{violation.nicknameKeyword.size}")
            String nickname,
            @Schema(description = "신고당한 회원의 이름 (전체가 정확히 같아야 한다)", example = "홍길동")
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
            return new SearchQuery(status, reasonCode, reportedUserUuid, source, nickname, name);
        }
    }

    /** 목록 조건. null 은 조건 없음 */
    public record SearchQuery(ReportStatusCode status, ReportReasonCode reasonCode, String reportedUserUuid, ReportSourceCode source, String nickname, String name) {

        public SearchQuery(ReportStatusCode status, ReportReasonCode reasonCode, String reportedUserUuid, ReportSourceCode source) {
            this(status, reasonCode, reportedUserUuid, source, null, null);
        }
    }

    @Schema(description = "신고 목록의 한 줄")
    public record ReportSummary(
            @Schema(description = "신고 번호", example = "1") Long reportId,
            @Schema(description = "처리 상태 (RECEIVED: 접수, REVIEWED: 확정 대기, ACCEPTED: 확정, REJECTED: 기각)", example = "RECEIVED") ReportStatusCode status,
            @Schema(description = "사유", example = "ABUSE") ReportReasonCode reasonCode,
            @Schema(description = "신고당한 회원") Member reported,
            @Schema(description = "신고한 회원") Member reporter,
            @Schema(description = "접수 일시", example = "2026-12-24 10:00:00") LocalDateTime reportedAt,
            @Schema(description = "1차 검토 일시. 검토 전이면 null", example = "2026-12-24 11:00:00") LocalDateTime handledAt,
            @Schema(description = "신고 출처 (FRIEND: 친구찾기, DATE: 소개팅, MATCH: 맞선)", example = "DATE") ReportSourceCode source
    ) {
    }

    @Schema(description = "신고 상세")
    public record ReportDetail(
            @Schema(description = "목록과 같은 기본 정보") ReportSummary summary,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "신고 내용. HTML 이 아닌 일반 글자이므로 글자로만 보여 준다", example = "채팅에서 계속 욕설을 합니다.") String description,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "1차 검토의 판단 근거. 글자로만 보여 준다. 검토 전이면 null", example = "첨부한 대화 화면에서 욕설 3회 확인") String handledMemo,
            @Schema(description = "1차 검토한 관리자 아이디. 검토 전이거나 아이디가 없는 관리자면 null", example = "manager01") String handledByLoginId,
            @Schema(description = "증거 파일 (올린 순서)") List<FileResponse> files,
            @Schema(description = "함께 저장한 최근 대화 수 (최대 50). 대화한 적이 없으면 0", example = "50") long chatMessageCount,
            @Schema(description = "1차 검토에서 정한 위반 항목", example = "ABUSE") ReportReasonCode violationCode,
            @Schema(description = "위반 점수. 같은 사건으로 묶었으면 0", example = "1") Integer violationPoints,
            @Schema(description = "같은 사건으로 먼저 확정한 신고 번호", example = "1") Long sameIncidentReportId,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "2차 확인 의견. 상태가 RECEIVED 인데 값이 있으면 돌려보낸 이유다. 글자로만 보여 준다", example = "증거 확인함") String confirmedMemo,
            @Schema(description = "2차 확인한 관리자 아이디", example = "admin01") String confirmedByLoginId,
            @Schema(description = "2차 확인 일시", example = "2026-12-25 11:00:00") LocalDateTime confirmedAt,
            @Schema(description = "신고당한 회원의 최근 2년 위반 점수", example = "2") long currentPoints,
            @Schema(description = "이 신고로 받은 제재. 확정 전이거나 같은 사건으로 묶었으면 null") SanctionDto.SanctionResponse sanction,
            @Schema(description = "보관 기간이 지나 신고 내용, 증거 파일, 대화를 지운 일시. 지우기 전이면 null", example = "2028-12-25 05:10:00") LocalDateTime evidencePurgedAt
    ) {
    }

    @Schema(description = "신고 증거 파일")
    public record FileResponse(
            @Schema(description = "파일 번호", example = "1") Long fileId,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "회원이 올린 파일 이름. 내려받을 때 쓰고, 화면에는 글자로만 보여 준다", example = "대화내용.png") String fileName,
            @Schema(description = "화면에 이미지로 보여 줄 수 있는지. false 면 내려받기만 한다", example = "true") boolean image,
            @Schema(description = "파일 크기 (바이트)", example = "204800") Long size,
            @Schema(description = "파일 주소. 로그인 토큰을 함께 보내야 한다 (img 태그 대신 fetch 로 받아 표시)",
                    example = "/api/member/v1/admin/reports/1/files/1") String url
    ) {
        public static FileResponse from(UserReportFileEntity file) {
            return new FileResponse(file.getId(), file.getOriginalName(), file.isImage(), file.getFileSize(),
                    "/api/member/v1/admin/reports/" + file.getReportId() + "/files/" + file.getId());
        }
    }

    @Schema(name = "ReportChatMessage", description = "신고할 때 함께 저장한 대화")
    public record ChatMessage(
            @Schema(description = "대화 번호", example = "150") Long messageId,
            @Schema(description = "신고당한 회원이 보냈는지. false 면 신고한 회원", example = "true") boolean fromReported,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "내용. 글자로만 보여 준다. 사진이면 null", example = "안녕하세요!") String content,
            @Schema(description = "사진 주소. 글이면 null. 로그인 토큰을 함께 보내야 한다", example = "/api/member/v1/admin/reports/1/messages/150/image") String imageUrl,
            @Schema(description = "보낸 일시", example = "2026-12-25 10:00:00") LocalDateTime sentAt
    ) {
        /** 대화 내용이 로그에 남지 않게 한다 */
        @Override
        public String toString() {
            return "ChatMessage[messageId=" + messageId + "]";
        }
    }

    /** 내려보낼 파일 */
    public record FileContent(String fileName, String contentType, byte[] content) {
    }

    @Schema(description = "신고에 나오는 회원")
    public record Member(
            @Schema(description = "회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e") String userUuid,
            @Schema(description = "닉네임", example = "별빛여행자") String nickname,
            @Schema(description = "가린 이름. 개인정보를 지운 회원이면 null", example = "홍*동") String name,
            @Schema(description = "회원 상태", example = "NORMAL") UserStatusCode status,
            @Schema(description = "누적 신고 횟수 (기각된 것도 센다)", example = "3") Integer reportCount
    ) {
    }
}
