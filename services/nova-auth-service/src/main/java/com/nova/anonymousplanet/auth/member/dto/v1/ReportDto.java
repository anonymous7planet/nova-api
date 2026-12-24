package com.nova.anonymousplanet.auth.member.dto.v1;

import com.nova.anonymousplanet.auth.member.constant.ReportReasonCode;
import com.nova.anonymousplanet.auth.member.constant.ReportStatusCode;
import com.nova.anonymousplanet.auth.member.entity.UserReportFileEntity;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.security.activity.ActivityReason;
import com.nova.anonymousplanet.security.xss.PlainTextSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonSerialize;

import java.time.LocalDateTime;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.dto.v1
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
            @Schema(description = "사유 (SPAM: 스팸·광고, ABUSE: 욕설·비속어, THREAT: 위협, SEXUAL_HARASSMENT: 성희롱, FAKE_PROFILE: 가짜 프로필, OTHER: 기타)", example = "ABUSE")
            @NotNull(message = "{violation.report.reason.required}")
            ReportReasonCode reasonCode,
            @Schema(description = "자세한 내용 (최대 1000자). 사유가 OTHER 면 필수", example = "채팅에서 계속 욕설을 합니다.")
            @Size(max = 1000, message = "{violation.report.description.size}")
            String description
    ) {
        public CreateRequest {
            description = description == null || description.isBlank() ? null : description.trim();
        }
    }

    @Schema(description = "신고 처리 요청")
    public record HandleRequest(
            @Schema(description = "true 면 인정, false 면 기각", example = "true")
            @NotNull(message = "{violation.report.accepted.required}")
            Boolean accepted,
            @Schema(description = "처리 메모 (최대 200자). 관리자 화면에만 보인다", example = "채팅 내용 확인, 정지 요청함")
            @NotBlank(message = "{violation.report.memo.required}")
            @Size(max = 200, message = "{violation.report.memo.size}")
            String memo
    ) implements ActivityReason {
        /** 활동 기록의 사유 칸에 남는다 */
        @Override
        public String reason() {
            return memo;
        }
    }

    /** 목록 조건. null 은 조건 없음 */
    public record SearchQuery(ReportStatusCode status, ReportReasonCode reasonCode, String reportedUserUuid) {
    }

    @Schema(description = "신고 목록의 한 줄")
    public record ReportSummary(
            @Schema(description = "신고 번호", example = "1") Long reportId,
            @Schema(description = "처리 상태 (RECEIVED: 접수, ACCEPTED: 인정, REJECTED: 기각)", example = "RECEIVED") ReportStatusCode status,
            @Schema(description = "사유", example = "ABUSE") ReportReasonCode reasonCode,
            @Schema(description = "신고당한 회원") Member reported,
            @Schema(description = "신고한 회원") Member reporter,
            @Schema(description = "접수 일시", example = "2026-12-24 10:00:00") LocalDateTime reportedAt,
            @Schema(description = "처리 일시. 처리 전이면 null", example = "2026-12-24 11:00:00") LocalDateTime handledAt
    ) {
    }

    @Schema(description = "신고 상세")
    public record ReportDetail(
            @Schema(description = "목록과 같은 기본 정보") ReportSummary summary,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "신고 내용. HTML 이 아닌 일반 글자이므로 글자로만 보여 준다", example = "채팅에서 계속 욕설을 합니다.") String description,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "처리 메모. 글자로만 보여 준다. 처리 전이면 null", example = "채팅 내용 확인, 정지 요청함") String handledMemo,
            @Schema(description = "처리한 관리자 아이디. 처리 전이거나 아이디가 없는 관리자면 null", example = "manager01") String handledByLoginId,
            @Schema(description = "증거 파일 (올린 순서)") List<FileResponse> files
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
                    example = "/api/auth/v1/admin/reports/1/files/1") String url
    ) {
        public static FileResponse from(UserReportFileEntity file) {
            return new FileResponse(file.getId(), file.getOriginalName(), file.isImage(), file.getFileSize(),
                    "/api/auth/v1/admin/reports/" + file.getReportId() + "/files/" + file.getId());
        }
    }

    /** 내려보낼 파일 */
    public record FileContent(String fileName, String contentType, byte[] content) {
    }

    @Schema(description = "신고에 나오는 회원")
    public record Member(
            @Schema(description = "회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e") String userUuid,
            @Schema(description = "닉네임", example = "별빛여행자") String nickname,
            @Schema(description = "회원 상태", example = "NORMAL") UserStatusCode status,
            @Schema(description = "누적 신고 횟수 (기각된 것도 센다)", example = "3") Integer reportCount
    ) {
    }
}
