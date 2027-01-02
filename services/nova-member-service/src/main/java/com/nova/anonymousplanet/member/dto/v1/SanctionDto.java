package com.nova.anonymousplanet.member.dto.v1;

import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.member.constant.ReportReasonCode;
import com.nova.anonymousplanet.member.constant.SanctionTypeCode;
import com.nova.anonymousplanet.member.entity.UserSanctionEntity;
import com.nova.anonymousplanet.member.repository.UserSanctionRepository;
import com.nova.anonymousplanet.security.activity.ActivityReason;
import com.nova.anonymousplanet.security.xss.PlainTextSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonSerialize;

import java.time.LocalDateTime;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.dto.v1
 * fileName : SanctionDto
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 회원 제재 요청·응답
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public record SanctionDto() {

    @Schema(description = "제재 목록 조건")
    public record SearchRequest(
            @Schema(description = "제재받은 회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e")
            @Size(max = 40)
            String userUuid,
            @Schema(description = "제재 종류 (WARNING, SUSPENSION, PERMANENT_REVIEW, PERMANENT)", example = "PERMANENT_REVIEW")
            SanctionTypeCode type,
            @Schema(description = "제재받은 회원의 닉네임 (일부만 입력해도 된다)", example = "별빛")
            @Size(max = 20, message = "{violation.nicknameKeyword.size}")
            String nickname,
            @Schema(description = "제재받은 회원의 이름 (전체가 정확히 같아야 한다)", example = "홍길동")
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
    }

    @Schema(description = "제재 취소 요청")
    public record CancelRequest(
            @Schema(description = "취소 사유 (최대 200자)", example = "증거를 다시 확인한 결과 위반이 아님")
            @NotBlank(message = "{violation.sanction.reason.required}")
            @Size(max = 200, message = "{violation.sanction.reason.size}")
            String reason
    ) implements ActivityReason {
    }

    @Schema(description = "영구 정지 결정 요청")
    public record PermanentRequest(
            @Schema(description = "true 면 영구 정지, false 면 정해진 기간만 정지", example = "true")
            @NotNull(message = "{violation.sanction.permanent.required}")
            Boolean permanent,
            @Schema(description = "결정 이유 (최대 200자). 관리자 활동 기록에 남는다", example = "위협을 여러 번 반복함")
            @NotBlank(message = "{violation.sanction.reason.required}")
            @Size(max = 200, message = "{violation.sanction.reason.size}")
            String reason
    ) implements ActivityReason {
    }

    @Schema(description = "회원 제재 (관리자용)")
    public record SanctionResponse(
            @Schema(description = "제재 번호", example = "1") Long sanctionId,
            @Schema(description = "제재받은 회원 uuid", example = "0f8fad5b-d9cb-469f-a165-70867728950e") String userUuid,
            @Schema(description = "닉네임", example = "별빛여행자") String nickname,
            @Schema(description = "가린 이름. 개인정보를 지운 회원이면 null", example = "홍*동") String name,
            @Schema(description = "근거가 된 신고 번호", example = "1") Long reportId,
            @Schema(description = "위반 항목", example = "ABUSE") ReportReasonCode violationCode,
            @Schema(description = "위반 점수", example = "1") Integer points,
            @Schema(description = "이 제재까지 더한 최근 2년 점수", example = "3") Integer totalPoints,
            @Schema(description = "제재 종류 (WARNING: 경고, SUSPENSION: 기간 정지, PERMANENT_REVIEW: 영구 정지 검토(30일 정지 중), PERMANENT: 영구 정지)",
                    example = "SUSPENSION") SanctionTypeCode type,
            @Schema(description = "시작 일시", example = "2026-12-25 10:00:00") LocalDateTime startedAt,
            @Schema(description = "정지 종료 일시. 경고와 영구 정지는 null", example = "2027-01-09 10:00:00") LocalDateTime endsAt,
            @Schema(description = "취소 일시. 취소하지 않았으면 null", example = "2026-12-26 10:00:00") LocalDateTime cancelledAt,
            @JsonSerialize(using = PlainTextSerializer.class)
            @Schema(description = "취소 사유. 글자로만 보여 준다", example = "증거를 다시 확인한 결과 위반이 아님") String cancelReason,
            @Schema(description = "취소한 관리자 아이디", example = "planet01") String cancelledByLoginId,
            @Schema(description = "심각한 위반으로 바로 정지한 제재인지", example = "false") boolean serious
    ) {
        public static SanctionResponse from(UserSanctionRepository.Row row, String cancelledByLoginId, String name) {
            return new SanctionResponse(row.sanctionId(), row.userUuid(), row.nickname(), name, row.reportId(), row.violationCode(), row.points(),
                    row.totalPoints(), row.type(), row.startedAt(), row.endsAt(), row.cancelledAt(), row.cancelReason(), cancelledByLoginId,
                    row.serious() == YesNoCode.YES);
        }
    }

    @Schema(description = "내 제재")
    public record MySanctions(
            @Schema(description = "최근 2년 위반 점수", example = "2") long currentPoints,
            @Schema(description = "받은 제재 (나중에 받은 것부터, 취소된 것은 뺀다)") List<MySanction> sanctions
    ) {
    }

    @Schema(description = "내가 받은 제재 하나")
    public record MySanction(
            @Schema(description = "제재 번호. 새 제재인지 구분할 때 쓴다", example = "1") Long sanctionId,
            @Schema(description = "제재 종류 (WARNING: 경고, SUSPENSION: 기간 정지, PERMANENT: 영구 정지)", example = "WARNING") SanctionTypeCode type,
            @Schema(description = "위반 항목", example = "ABUSE") ReportReasonCode violationCode,
            @Schema(description = "위반 점수", example = "1") Integer points,
            @Schema(description = "시작 일시", example = "2026-12-25 10:00:00") LocalDateTime startedAt,
            @Schema(description = "정지 종료 일시. 경고면 null", example = "2027-01-09 10:00:00") LocalDateTime endsAt
    ) {
        public static MySanction from(UserSanctionEntity sanction) {
            SanctionTypeCode type = sanction.getType() == SanctionTypeCode.PERMANENT_REVIEW ? SanctionTypeCode.SUSPENSION : sanction.getType();
            return new MySanction(sanction.getId(), type, sanction.getViolationCode(), sanction.getPoints(), sanction.getStartedAt(), sanction.getEndsAt());
        }
    }
}
