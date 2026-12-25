package com.nova.anonymousplanet.auth.member.constant;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.core.util.EnumUtils;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.constant
 * fileName : SignupApprovalCode
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 가입 승인 상태. 따로 저장하지 않고 회원 상태와 반려 일시로 정한다 (UserProfileEntity.getApproval)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum SignupApprovalCode implements BaseEnum<String> {

    WAITING("WAITING", "승인 대기"),
    REJECTED("REJECTED", "반려"),
    APPROVED("APPROVED", "승인됨 (승인 없이 가입한 회원 포함)")
    ;

    private final String code;
    private final String desc;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static SignupApprovalCode fromCode(String code) {
        return EnumUtils.fromCode(SignupApprovalCode.class, code);
    }
}
