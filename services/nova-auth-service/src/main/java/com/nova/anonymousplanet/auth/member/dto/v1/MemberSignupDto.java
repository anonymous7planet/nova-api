package com.nova.anonymousplanet.auth.member.dto.v1;

import org.springframework.web.multipart.MultipartFile;
import com.nova.anonymousplanet.auth.dto.v1.command.UserAuthCommand;
import com.nova.anonymousplanet.core.constant.*;
import com.nova.anonymousplanet.sample.constant.HobbyCode;
import com.nova.anonymousplanet.core.validation.AgreedYes;
import com.nova.anonymousplanet.core.validation.Password;
import com.nova.anonymousplanet.core.validation.PhoneNumber;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.dto.v1
 * fileName : MemberSignupDto
 * author : Jinhong Min
 * date : 2026-01-24
 * description : 회원가입 요청. 계정(SignupRequest)과 프로필(ProfileCreateRequest)을 따로 받는다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-01-24      Jinhong Min      최초 생성
 * 2026-12-22      Jinhong Min      문자열 길이 제한(@Size) 추가 (긴 값이 DB 오류 500 대신 400이 되도록)
 * 2026-12-22      Jinhong Min      검증 문구를 메시지 키({violation.*})로 변경 (4개 언어)
 * 2026-12-22      Jinhong Min      재사용 검증 어노테이션(@Password, @PhoneNumber, @AgreedYes)으로 변경
 * 2026-12-23      Jinhong Min      이메일 인증 확인증(emailVerificationToken) 추가
 * 2026-12-27      Jinhong Min      계정과 프로필을 두 단계로 나눔
 * 2026-12-27      Jinhong Min      프로필은 닉네임·사진·관심사만 받고, 성별은 남성·여성만 받음
 * ==============================================
 */
public record MemberSignupDto() {

    /**
     * 회원가입 요청 (가입 1단계). 계정만 만든다
     */
    @Schema(description = "회원가입 요청. 계정만 만들고 프로필은 가입한 뒤 따로 받는다")
    public record SignupRequest(


            // privacy
            @NotBlank(message = "{violation.email.required}")
            @Email(message = "{violation.email.format}")
            @Schema(description = "로그인 이메일", example = "user@example.com", requiredMode = Schema.RequiredMode.REQUIRED)
            @Size(max = 254, message = "{violation.email.size}")
            String email,

            @NotBlank(message = "{violation.password.required}")
            @Password
            @Schema(description = "비밀번호. 8~25자, 영문 대소문자·숫자·특수문자를 각각 포함", example = "Password1!", requiredMode = Schema.RequiredMode.REQUIRED)
            String password,

            @NotBlank(message = "{violation.passwordConfirm.required}")
            @Schema(description = "비밀번호 확인. password와 같아야 한다", example = "Password1!", requiredMode = Schema.RequiredMode.REQUIRED)
            String passwordConfirm,

            @NotBlank(message = "{violation.name.required}")
            @Schema(description = "이름", example = "홍길동", requiredMode = Schema.RequiredMode.REQUIRED)
            @Size(max = 50, message = "{violation.name.size}")
            String name,

            @NotBlank(message = "{violation.phoneNumber.required}")
            @PhoneNumber
            @Schema(description = "휴대폰 번호 (숫자만)", example = "01012345678", requiredMode = Schema.RequiredMode.REQUIRED)
            String phoneNumber,

            @NotBlank(message = "{violation.ci.required}")
            @Schema(description = "본인인증 CI 값", example = "test-ci-value", requiredMode = Schema.RequiredMode.REQUIRED)
            @Size(max = 100, message = "{violation.ci.size}")
            String ci,

            @NotBlank(message = "{violation.city.required}")
            @Schema(description = "거주 시/도", example = "서울", requiredMode = Schema.RequiredMode.REQUIRED)
            @Size(max = 50, message = "{violation.city.size}")
            String city,

            @NotBlank(message = "{violation.district.required}")
            @Schema(description = "거주 구/군", example = "강남구", requiredMode = Schema.RequiredMode.REQUIRED)
            @Size(max = 50, message = "{violation.district.size}")
            String district,


            // 본인 확인 값. 가입한 뒤에는 바꿀 수 없다
            @NotNull(message = "{violation.birthDate.required}")
            @Past(message = "{violation.birthDate.past}")
            @Schema(description = "생년월일", example = "1990-01-01", requiredMode = Schema.RequiredMode.REQUIRED)
            LocalDate birthDate,

            @NotNull(message = "{violation.gender.required}")
            @Schema(description = "성별 코드 (M: 남성, F: 여성)", example = "M", requiredMode = Schema.RequiredMode.REQUIRED)
            GenderCode gender,

            /* --- 약관 동의 관련 (필수: 이용약관·개인정보 수집은 Y여야 한다. 선택: 위치기반·마케팅) --- */
            @NotNull(message = "{violation.isTermsAgreed.required}")
            @AgreedYes(message = "{violation.isTermsAgreed.must-agree}")
            @Schema(description = "서비스 이용약관 동의. Y여야 가입된다", example = "Y", requiredMode = Schema.RequiredMode.REQUIRED)
            YesNoCode isTermsAgreed,

            @NotNull(message = "{violation.isPrivacyAgreed.required}")
            @AgreedYes(message = "{violation.isPrivacyAgreed.must-agree}")
            @Schema(description = "개인정보 수집·이용 동의. Y여야 가입된다", example = "Y", requiredMode = Schema.RequiredMode.REQUIRED)
            YesNoCode isPrivacyAgreed,

            @NotNull(message = "{violation.isLocationAgreed.required}")
            @Schema(description = "위치기반 서비스 동의 (Y/N)", example = "N", requiredMode = Schema.RequiredMode.REQUIRED)
            YesNoCode isLocationAgreed,

            @NotNull(message = "{violation.isMarketingAgreed.required}")
            @Schema(description = "마케팅 활용 동의 (Y/N)", example = "N", requiredMode = Schema.RequiredMode.REQUIRED)
            YesNoCode isMarketingAgreed,

            @Schema(hidden = true)
            @Size(max = 10, message = "{violation.loginProvider.size}")
            String loginProvider,   // 지금은 쓰지 않음 (선택, 예전 형식 호환용). 이메일·비밀번호 가입은 서버가 LOCAL로 저장한다

            @Schema(description = "이메일 인증 확인증. POST /v1/signup/email/verify 의 응답 값. 서버가 이메일 인증을 켰을 때만 필수", example = "q3Zk0c7m...")
            @Size(max = 100, message = "{violation.emailVerificationToken.size}")
            String emailVerificationToken
    ) {
        /**
         * 비밀번호와 비밀번호 확인이 같은지 검사한다. 요청 검증(@Valid) 때 자동으로 실행되고, 다르면 400이다.
         * 둘 중 하나가 비어 있으면 @NotBlank 가 알려 주므로 여기서는 통과시킨다 (오류 문구가 겹치지 않도록).
         */
        @JsonIgnore // 요청·응답 JSON과 API 문서에 나오지 않도록
        @AssertTrue(message = "{violation.passwordConfirm.mismatch}")
        public boolean isPasswordMatch() {
            if (password == null || password.isBlank() || passwordConfirm == null || passwordConfirm.isBlank()) {
                return true;
            }
            return password.equals(passwordConfirm);
        }


        /** 이성을 소개하는 서비스라 남성·여성만 가입한다. 비어 있으면 @NotNull 이 알려 준다 */
        @JsonIgnore
        @AssertTrue(message = "{violation.gender.not-allowed}")
        public boolean isGenderAllowed() {
            return gender != GenderCode.OTHER;
        }

        /**
         * 공통 계정 만들기(UserAuthService.register)에 넘길 값
         */
        public UserAuthCommand.RegisterCommand toRegisterCommand() {
            return new UserAuthCommand.RegisterCommand(
                    email, password, name, phoneNumber, ci, city, district, birthDate, gender,
                    isTermsAgreed, isPrivacyAgreed, isLocationAgreed, isMarketingAgreed
            );
        }
    }

    /**
     * 가입한 회원의 프로필 (가입 2단계). 생년월일·성별·사는 곳은 가입할 때 받은 계정 값을 쓴다.
     * 나머지 항목(키, 직업 등)은 소개팅/맞선을 켜기 전에 프로필 수정으로 채운다
     */
    @Schema(description = "프로필 만들기 요청")
    public record ProfileCreateRequest(
            @NotBlank(message = "{violation.nickname.required}")
            @Size(min = 2, max = 10, message = "{violation.nickname.size}")
            @Pattern(regexp = "^[가-힣a-zA-Z0-9]+$", message = "{violation.nickname.format}")
            @Schema(description = "닉네임. 2~10자, 한글·영문·숫자만. 다른 회원과 같을 수 없다", example = "별빛여행자", requiredMode = Schema.RequiredMode.REQUIRED)
            String nickname,

            @NotNull(message = "{violation.photo.required}")
            @Schema(description = "프로필 사진 1장 (JPEG·PNG, 10MB 까지)", requiredMode = Schema.RequiredMode.REQUIRED)
            MultipartFile photo,

            @Size(max = 5, message = "{violation.hobbies.size}")
            @Schema(description = "관심사 코드 최대 5개 (선택). 같은 값은 한 번만 저장한다", example = "[\"TRAVEL\", \"MOVIE\"]")
            List<@NotNull(message = "{violation.hobbies.required}") HobbyCode> hobbies
    ) {

        /** 관심사. 같은 값은 한 번만 남긴다 (보낸 순서 유지) */
        public List<HobbyCode> toHobbies() {
            return hobbies == null ? List.of() : List.copyOf(new LinkedHashSet<>(hobbies));
        }
    }

    /**
     * 자기소개 한 개
     */
    @Schema(description = "자기소개 (예시 도메인)")
    public record IntroductionRequest(
            @NotBlank(message = "{violation.introductionTitle.required}")
            @Size(max = 100, message = "{violation.introductionTitle.size}")
            @Schema(description = "제목 (최대 100자)", example = "주말에는 이렇게 지내요", requiredMode = Schema.RequiredMode.REQUIRED)
            String title,

            @NotBlank(message = "{violation.introductionContent.required}")
            @Size(max = 1000, message = "{violation.introductionContent.size}")
            @Schema(description = "내용 (최대 1000자)", example = "산책하고 카페에서 책을 읽어요.", requiredMode = Schema.RequiredMode.REQUIRED)
            String content
    ) {}
}
