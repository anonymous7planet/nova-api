package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.member.constant.SanctionTypeCode;

import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : SanctionPolicy
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 점수에 따른 제재 기준. 점수·기간을 바꾸려면 여기와 ReportReasonCode 를 고친다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public record SanctionPolicy(SanctionTypeCode type, int suspensionDays) {

    /** 점수를 더하는 기간. 이보다 오래된 제재의 점수는 세지 않는다 */
    static final int POINT_YEARS = 2;

    /** 최근 2년 합계 → 제재 */
    static SanctionPolicy of(int totalPoints) {
        if (totalPoints >= 10) {
            return new SanctionPolicy(SanctionTypeCode.PERMANENT_REVIEW, 30);
        }
        if (totalPoints >= 6) {
            return new SanctionPolicy(SanctionTypeCode.SUSPENSION, 30);
        }
        if (totalPoints >= 3) {
            return new SanctionPolicy(SanctionTypeCode.SUSPENSION, 15);
        }
        return new SanctionPolicy(SanctionTypeCode.WARNING, 0);
    }

    /** 정지가 끝나는 일시. 경고면 null */
    LocalDateTime endsAt(LocalDateTime startedAt) {
        return suspensionDays == 0 ? null : startedAt.plusDays(suspensionDays);
    }
}
