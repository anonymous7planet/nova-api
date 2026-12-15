package com.nova.anonymousplanet.auth.dto.v1;

import com.nova.anonymousplanet.core.constant.*;
import jakarta.validation.constraints.*;

/*
  projectName : nova-api
  packageName : com.nova.anonymousplanet.auth.dto
  fileName : AuthDto
  author : Jinhong Min
  date : 2025-11-04
  description : 
  ==============================================
  DATE            AUTHOR          NOTE
  ----------------------------------------------
  2025-11-04      Jinhong Min      최초 생성
  ==============================================
 */
public record UserAuthDto() {

    /**
     * Login
     * @param email 아이디
     * @param password 비밀번호
     * @param deviceId 기계아이디 (선택, 예전 형식 호환용. 서버는 읽지 않고 X-Device-Id 헤더 값을 쓴다)
     */
    public record LoginRequest(
        @Email(message = "이메일 형식이 올바르지 않습니다.")
        @NotBlank(message = "이메일은 필수입니다.")
        String email,

        @NotBlank(message = "비밀번호는 필수입니다.")
        String password,

        String deviceId   // 지금은 쓰지 않음: 기기 ID는 X-Device-Id 헤더로 받는다 (UserAuthController)
    ) {
    }

    public record LoginResponse(
        // 1. 사용자 식별 정보
        String email,      // email
        String name,       // 이름
        GenderCode gender, // 성별
        // 2. 토큰 정보
        TokenDto.IssueResponse tokenInfo     // Access Token 및 Refresh Token 정보 DTO
    ) {
    }
}
