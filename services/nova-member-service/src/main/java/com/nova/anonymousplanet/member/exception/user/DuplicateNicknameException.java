package com.nova.anonymousplanet.member.exception.user;

import com.nova.anonymousplanet.member.exception.MemberErrorCode;
import com.nova.anonymousplanet.core.exception.category.ConflictException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.exception.user
 * fileName : DuplicateNicknameException
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 닉네임 중복 (409). 가입할 때 같은 닉네임이 있으면 던진다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * 2026-12-22      Jinhong Min      HTTP 상태별 예외 계층으로 상속 구조 변경
 * ==============================================
 */
public class DuplicateNicknameException extends ConflictException {

    public DuplicateNicknameException() {
        super(MemberErrorCode.NICKNAME_ALREADY_EXISTS);
    }
}
