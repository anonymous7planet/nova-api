package com.nova.anonymousplanet.member.constant;

import com.nova.anonymousplanet.core.constant.BaseEnum;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import java.time.LocalDate;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.constant
 * fileName : LastActiveCode
 * author : Jinhong Min
 * date : 2027-01-01
 * description : 다른 회원에게 보여 주는 접속 표시. 정확한 시각은 알려 주지 않는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-01      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum LastActiveCode implements BaseEnum<String> {

    TODAY("TODAY", "오늘 접속", 0),
    WITHIN_3_DAYS("WITHIN_3_DAYS", "3일 이내 접속", 2),
    WITHIN_WEEK("WITHIN_WEEK", "1주일 이내 접속", 6)
    ;

    private final String code;
    private final String desc;
    private final int daysAgo;

    @Override
    public String getName() {
        return this.name();
    }

    /** 날짜(한국)만 비교한다. 1주일보다 오래됐거나 접속한 적이 없으면 null */
    public static LastActiveCode of(LocalDate lastLogin, LocalDate today) {
        if (lastLogin == null) {
            return null;
        }
        for (LastActiveCode code : values()) {
            if (!lastLogin.isBefore(today.minusDays(code.daysAgo))) {
                return code;
            }
        }
        return null;
    }
}
