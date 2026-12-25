package com.nova.anonymousplanet.auth.member.constant;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.core.util.EnumUtils;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.constant
 * fileName : MemberSortCode
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 관리자 회원 목록의 정렬
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Getter
@RequiredArgsConstructor
public enum MemberSortCode implements BaseEnum<String> {

    JOINED("JOINED", "최근 가입 순", Sort.by(Sort.Direction.DESC, "id")), // 회원 번호는 가입 순서다
    LAST_LOGIN("LAST_LOGIN", "최근 로그인 순 (로그인한 적 없는 회원은 맨 뒤)", Sort.by(Sort.Direction.DESC, "user.lastLoginAt", "id")),
    REPORT_COUNT("REPORT_COUNT", "신고 많은 순", Sort.by(Sort.Direction.DESC, "user.reportCount", "id"))
    ;

    private final String code;
    private final String desc;
    /** 값이 같은 회원이 다음 페이지에 또 나오지 않도록 끝에 회원 번호를 둔다 */
    private final Sort sort;

    @Override
    public String getName() {
        return this.name();
    }

    @JsonCreator
    public static MemberSortCode fromCode(String code) {
        return EnumUtils.fromCode(MemberSortCode.class, code);
    }
}
