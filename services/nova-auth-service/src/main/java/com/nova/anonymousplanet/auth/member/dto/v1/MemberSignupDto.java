package com.nova.anonymousplanet.auth.member.dto.v1;

import com.nova.anonymousplanet.auth.dto.v1.command.UserAuthCommand;
import com.nova.anonymousplanet.auth.member.dto.v1.command.MemberCommand;
import com.nova.anonymousplanet.core.constant.*;
import com.nova.anonymousplanet.sample.constant.BloodTypeCode;
import com.nova.anonymousplanet.sample.constant.EducationLevelCode;
import com.nova.anonymousplanet.sample.constant.JobCategoryCode;
import com.nova.anonymousplanet.sample.constant.MbtiCode;
import com.nova.anonymousplanet.sample.constant.ReligionCode;
import com.nova.anonymousplanet.core.util.RegexUtils;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.dto.v1
 * fileName : MemberSignupDto
 * author : Jinhong Min
 * date : 2026-01-24
 * description : 예시 회원가입 요청. 계정 항목(이메일·비밀번호 등)과 예시 프로필 항목(MBTI·키 등)을 함께 받는다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-01-24      Jinhong Min      최초 생성
 * 2026-12-22      Jinhong Min      문자열 길이 제한(@Size) 추가 (긴 값이 DB 오류 500 대신 400이 되도록)
 * ==============================================
 */
public record MemberSignupDto() {

    /**
     * 회원가입 요청 DTO
     */
    @Schema(description = "회원가입 요청 (예시 도메인)")
    public record SignupRequest(


            // privacy
            @NotBlank(message = "이메일은 필수입니다.")
            @Email(message = "이메일 형식이 올바르지 않습니다.")
            @Schema(description = "로그인 이메일", example = "user@example.com", requiredMode = Schema.RequiredMode.REQUIRED)
            @Size(max = 254, message = "이메일은 254자 이하로 입력해주세요.")
            String email,

            @NotBlank(message = "비밀번호는 필수입니다.")
            @Pattern(regexp = RegexUtils.PASSWORD_REGEX,
                    message = "비밀번호는 8~25자 내외이며, 영문 대소문자, 숫자, 특수문자를 각각 포함해야 합니다.")
            @Schema(description = "비밀번호. 8~25자, 영문 대소문자·숫자·특수문자를 각각 포함", example = "Password1!", requiredMode = Schema.RequiredMode.REQUIRED)
            String password,

            @NotBlank(message = "비밀번호 확인은 필수입니다.")
            @Schema(description = "비밀번호 확인. password와 같아야 한다", example = "Password1!", requiredMode = Schema.RequiredMode.REQUIRED)
            String passwordConfirm,

            @NotBlank(message = "이름은 필수 입력값입니다.")
            @Schema(description = "이름", example = "홍길동", requiredMode = Schema.RequiredMode.REQUIRED)
            @Size(max = 50, message = "이름은 50자 이하로 입력해주세요.")
            String name,

            @NotBlank(message = "전화번호는 필수 입력값입니다.")
            @Pattern(regexp = RegexUtils.PHONE_REGEX, message = "올바른 휴대폰 번호 형식이 아닙니다.")
            @Schema(description = "휴대폰 번호 (숫자만)", example = "01012345678", requiredMode = Schema.RequiredMode.REQUIRED)
            String phoneNumber,

            @NotBlank(message = "본인인증 CI값은 필수입니다.")
            @Schema(description = "본인인증 CI 값", example = "test-ci-value", requiredMode = Schema.RequiredMode.REQUIRED)
            @Size(max = 100, message = "본인인증 CI값은 100자 이하여야 합니다.")
            String ci,

            @NotBlank(message = "거주 시/도는 필수입니다.")
            @Schema(description = "거주 시/도", example = "서울", requiredMode = Schema.RequiredMode.REQUIRED)
            @Size(max = 50, message = "거주 시/도는 50자 이하로 입력해주세요.")
            String city,

            @NotBlank(message = "거주 구/군은 필수입니다.")
            @Schema(description = "거주 구/군", example = "강남구", requiredMode = Schema.RequiredMode.REQUIRED)
            @Size(max = 50, message = "거주 구/군은 50자 이하로 입력해주세요.")
            String district,


            // profile
            @NotNull(message = "생년월일은 필수입니다.")
            @Past(message = "생년월일은 과거 날짜여야 합니다.")
            @Schema(description = "생년월일", example = "1990-01-01", requiredMode = Schema.RequiredMode.REQUIRED)
            LocalDate birthDate,

            @NotNull(message = "성별은 필수입니다.")
            @Schema(description = "성별 코드 (M: 남성, F: 여성)", example = "M", requiredMode = Schema.RequiredMode.REQUIRED)
            GenderCode gender,

            @NotNull(message = "MBTI는 필수입니다.")
            @Schema(description = "MBTI 코드", example = "INTJ", requiredMode = Schema.RequiredMode.REQUIRED)
            MbtiCode mbti,

            @NotNull(message = "혈액형은 필수입니다.")
            @Schema(description = "혈액형 코드", example = "A+", requiredMode = Schema.RequiredMode.REQUIRED)
            BloodTypeCode bloodType,

            @NotNull(message = "키 정보는 필수입니다.")
            @DecimalMin(value = "50.0", message = "키는 50cm 이상이어야 합니다.")
            @DecimalMax(value = "250.0", message = "키는 250cm 이하이어야 합니다.")
            @Schema(description = "키 (cm, 50.0~250.0)", example = "175.5", requiredMode = Schema.RequiredMode.REQUIRED)
            BigDecimal height, // 175.5 형태로 전달받음

            // --- 학력 상세 정보 ---
            @NotNull(message = "최종 학력 수준을 선택해주세요.")
            @Schema(description = "최종 학력 코드", requiredMode = Schema.RequiredMode.REQUIRED)
            EducationLevelCode educationLevel,

            @NotBlank(message = "출신 초등학교를 입력해주세요.")
            @Schema(description = "출신 초등학교", example = "서울초등학교", requiredMode = Schema.RequiredMode.REQUIRED)
            @Size(max = 100, message = "출신 초등학교는 100자 이하로 입력해주세요.")
            String elementarySchool,

            @NotBlank(message = "출신 중학교를 입력해주세요.")
            @Schema(description = "출신 중학교", example = "서울중학교", requiredMode = Schema.RequiredMode.REQUIRED)
            @Size(max = 100, message = "출신 중학교는 100자 이하로 입력해주세요.")
            String middleSchool,

            @NotBlank(message = "출신 고등학교를 입력해주세요.")
            @Schema(description = "출신 고등학교", example = "서울고등학교", requiredMode = Schema.RequiredMode.REQUIRED)
            @Size(max = 100, message = "출신 고등학교는 100자 이하로 입력해주세요.")
            String highSchool,

            @Schema(description = "출신 대학교 (선택)", example = "서울대학교")
            @Size(max = 100, message = "출신 대학교는 100자 이하로 입력해주세요.")
            String university, // 대졸 이상이 아닐 수 있으므로 NotBlank 제외

            @Schema(description = "전공 (선택)", example = "컴퓨터공학")
            @Size(max = 100, message = "전공은 100자 이하로 입력해주세요.")
            String major,

            // --- 직업 및 종교 ---
            @NotNull(message = "직업군을 선택해주세요.")
            @Schema(description = "직업군 코드", requiredMode = Schema.RequiredMode.REQUIRED)
            JobCategoryCode jobCategory,

            @NotBlank(message = "상세 직업 또는 직장을 입력해주세요.")
            @Schema(description = "상세 직업 또는 직장", example = "백엔드 개발자", requiredMode = Schema.RequiredMode.REQUIRED)
            @Size(max = 100, message = "상세 직업 또는 직장은 100자 이하로 입력해주세요.")
            String jobDetail,

            @NotNull(message = "종교를 선택해주세요.")
            @Schema(description = "종교 코드", requiredMode = Schema.RequiredMode.REQUIRED)
            ReligionCode religion,

            // --- 흡연 상세 ---
            @NotNull(message = "흡연 여부를 선택해주세요.")
            @Schema(description = "흡연 여부 (Y/N)", example = "N", requiredMode = Schema.RequiredMode.REQUIRED)
            YesNoCode isSmoker,

            @Min(value = 0, message = "흡연량은 0 이상이어야 합니다.")
            @Schema(description = "하루 흡연량 (개비, 선택)", example = "0")
            Integer smokingAmount,

            @Schema(description = "흡연 종류 (선택)")
            @Size(max = 50, message = "흡연 종류는 50자 이하로 입력해주세요.")
            String smokeType,

            // --- 음주 상세 ---
            @NotNull(message = "음주 여부를 선택해주세요.")
            @Schema(description = "음주 여부 (Y/N)", example = "Y", requiredMode = Schema.RequiredMode.REQUIRED)
            YesNoCode isDrinker,

            @Min(value = 0, message = "주량은 0 이상이어야 합니다.")
            @Schema(description = "주량 (병, 선택)", example = "1.5")
            Double drinkingAmount,

            @Schema(description = "주종 (선택)", example = "소주")
            @Size(max = 50, message = "음주 종류는 50자 이하로 입력해주세요.")
            String drinkingType,


            /* --- 약관 동의 관련 (필수: 이용약관·개인정보 수집은 Y여야 한다. 선택: 위치기반·마케팅) --- */
            @NotNull(message = "이용약관 동의는 필수입니다.")
            @Schema(description = "서비스 이용약관 동의. Y여야 가입된다", example = "Y", requiredMode = Schema.RequiredMode.REQUIRED)
            YesNoCode isTermsAgreed,

            @NotNull(message = "개인정보 수집 동의는 필수입니다.")
            @Schema(description = "개인정보 수집·이용 동의. Y여야 가입된다", example = "Y", requiredMode = Schema.RequiredMode.REQUIRED)
            YesNoCode isPrivacyAgreed,

            @NotNull(message = "위치기반 서비스 이용 동의 여부를 선택해주세요.")
            @Schema(description = "위치기반 서비스 동의 (Y/N)", example = "N", requiredMode = Schema.RequiredMode.REQUIRED)
            YesNoCode isLocationAgreed,

            @NotNull(message = "마케팅 동의 여부를 선택해주세요.")
            @Schema(description = "마케팅 활용 동의 (Y/N)", example = "N", requiredMode = Schema.RequiredMode.REQUIRED)
            YesNoCode isMarketingAgreed,


            // 기본 정보
            @Schema(hidden = true)
            @Size(max = 10, message = "로그인 제공자는 10자 이하여야 합니다.")
            String loginProvider   // 지금은 쓰지 않음 (선택, 예전 형식 호환용). 이메일·비밀번호 가입은 서버가 LOCAL로 저장한다
    ) {
        /**
         * 비밀번호와 비밀번호 확인이 같은지 검사한다. 요청 검증(@Valid) 때 자동으로 실행되고, 다르면 400이다.
         * 둘 중 하나가 비어 있으면 @NotBlank 가 알려 주므로 여기서는 통과시킨다 (오류 문구가 겹치지 않도록).
         */
        @JsonIgnore // 요청·응답 JSON과 API 문서에 나오지 않도록
        @AssertTrue(message = "비밀번호와 비밀번호 확인이 일치하지 않습니다.")
        public boolean isPasswordMatch() {
            if (password == null || password.isBlank() || passwordConfirm == null || passwordConfirm.isBlank()) {
                return true;
            }
            return password.equals(passwordConfirm);
        }

        /**
         * 서비스 이용약관에 동의(Y)했는지 검사한다. N이면 400이다.
         * 값이 비어 있으면 @NotNull 이 알려 주므로 여기서는 통과시킨다 (오류 문구가 겹치지 않도록).
         */
        @JsonIgnore // 요청·응답 JSON과 API 문서에 나오지 않도록
        @AssertTrue(message = "이용약관에 동의해야 가입할 수 있습니다.")
        public boolean isTermsAgreedYes() {
            return isTermsAgreed == null || isTermsAgreed == YesNoCode.YES;
        }

        /**
         * 개인정보 수집·이용에 동의(Y)했는지 검사한다. N이면 400이다.
         * 값이 비어 있으면 @NotNull 이 알려 주므로 여기서는 통과시킨다 (오류 문구가 겹치지 않도록).
         */
        @JsonIgnore // 요청·응답 JSON과 API 문서에 나오지 않도록
        @AssertTrue(message = "개인정보 수집·이용에 동의해야 가입할 수 있습니다.")
        public boolean isPrivacyAgreedYes() {
            return isPrivacyAgreed == null || isPrivacyAgreed == YesNoCode.YES;
        }
        /**
         * 공통 계정 만들기(UserAuthService.register)에 넘길 값
         */
        public UserAuthCommand.RegisterCommand toRegisterCommand() {
            return new UserAuthCommand.RegisterCommand(
                    email, password, name, phoneNumber, ci, city, district,
                    isTermsAgreed, isPrivacyAgreed, isLocationAgreed, isMarketingAgreed
            );
        }

        /**
         * 단순 정보성 데이터를 ProfileCommand로 변환 (암호화 필요 없음)
         */
        public MemberCommand.UserProfileCommand toProfileCommand() {
            return new MemberCommand.UserProfileCommand(
                    this.gender,
                    this.birthDate,
                    this.height,
                    this.mbti,
                    this.bloodType,
                    this.educationLevel,
                    this.elementarySchool,
                    this.middleSchool,
                    this.highSchool,
                    this.university,
                    this.major,
                    this.jobCategory,
                    this.jobDetail,
                    this.religion,
                    this.isSmoker,
                    this.smokingAmount != null ? this.smokingAmount : 0,
                    this.smokeType,
                    this.isDrinker,
                    this.drinkingAmount != null ? this.drinkingAmount : 0.0,
                    this.drinkingType
            );
        }
        public List<MemberCommand.UserProfileImageCommand> toProfileImagesCommand() {
            List<MemberCommand.UserProfileImageCommand> profileImages = new ArrayList<>();
            return profileImages;
        }
        public List<MemberCommand.UserIntroductionCommand> toIntroductionsCommand() {
            List<MemberCommand.UserIntroductionCommand> introductions = new ArrayList<>();
            return introductions;
        }
    }
}
