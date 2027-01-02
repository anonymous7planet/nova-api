package com.nova.anonymousplanet.auth.entity;

import java.time.LocalDate;
import com.nova.anonymousplanet.auth.dto.v1.command.UserAuthCommand;
import com.nova.anonymousplanet.core.constant.*;
import com.nova.anonymousplanet.persistence.common.BaseEntity;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.DynamicUpdate;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.entity
 * fileName : UserEntity
 * author : Jinhong Min
 * date : 2025-10-27
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-10-27      Jinhong Min      최초 생성
 * 2026-12-14      Jinhong Min      Hibernate @Comment(폐기 예정) → JPA 표준 @Column(comment) 로 변경
 * 2026-12-27      Jinhong Min      생년월일·성별 추가
 * ==============================================
 */
@Entity
@DynamicUpdate // 바뀐 칸만 저장한다. 신고 횟수는 DB 에서 바로 더하므로(UserReportRepository) 읽어 둔 옛 값으로 덮어쓰면 안 된다
@Table(name = "tb_user", indexes = {
        @Index(name = "idx_user_uuid", columnList = "user_uuid"),
        @Index(name = "idx_user_email_hash", columnList = "email_hash"), // 중복 검사 및 조회를 위해서 index추가
        @Index(name = "idx_user_phone_hash", columnList = "phone_number_hash"), // 중복 검사 및 조회를 위해서 index추가
        @Index(name = "idx_user_last_login", columnList = "last_login_at"), // 활동 유저 우선 조회를 위해서 index추가
        @Index(name = "idx_user_status", columnList = "status_code"),
        @Index(name = "idx_user_report_count", columnList = "report_count"), // 관리자 목록을 신고 횟수 순으로 볼 때 사용
        @Index(name = "idx_user_created_at", columnList = "created_at") // 가입자 수를 날짜로 셀 때 사용
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Builder
@AllArgsConstructor
public class UserEntity extends BaseEntity implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_id")
    private Long id;

    @Column(name = "user_uuid", nullable = false, unique = true, updatable = false, length = 40, comment = "외부 노출용 고유 식별값")
    private String uuid;

    @Column(name = "login_id", unique = true, length = 20, comment = "관리자 로그인 아이디 (소문자, 일반 회원은 NULL)")
    private String loginId;

    @Column(name = "email_hash", nullable = false, unique = true, length = 100, comment = "이메일 해시 (검색/중복체크용)")
    private String emailHash;

    @Column(name = "phone_number_hash", nullable = false, unique = true, length = 100, comment = "전화번호 해시 (중복가입 방지용)")
    private String phoneNumberHash;

    @Column(name = "ci_hash", unique = true, length = 100, comment = "CI 해시 (중복가입 방지용, 없을 수 있음)")
    private String ciHash; // 본인인증을 하지 않는 계정(관리자, 일부 소셜)은 null. 값이 있으면 중복될 수 없다

    @Column(name = "released_ci_hash", length = 100, comment = "재가입으로 비운 CI 해시 (같은 본인인증의 과거 기록 조회용)")
    private String releasedCiHash;

    @Column(name = "password", length = 300, comment = "비밀번호 (BCrypt 암호화, 소셜로그인시 null 가능)")
    private String password;

    @Builder.Default
    @Column(name = "password_change_required_yn", nullable = false, length = 1, comment = "비밀번호 변경 필요 여부 (초기 비밀번호 사용 중)")
    private YesNoCode passwordChangeRequired = YesNoCode.NO;

    @Column(name = "login_provider", nullable = false, length = 10, comment = "로그인 제공자 (LOCAL, KAKAO, APPLE 등)")
    private LoginProviderCode loginProvider; // 소셜 로그인 확장을 위해 추가

    @Column(name = "role_code", nullable = false, length = 20, comment = "권한 (USER, ADMIN 등)")
    private UserRoleCode role;

    // 가입할 때 받고 바꾸지 않는다. 프로필은 이 값을 복사해 쓴다. 관리자는 null
    @Column(name = "birth_date", comment = "생년월일 (일반 회원만, 개인정보를 지우면 NULL)")
    private LocalDate birthDate;

    @Column(name = "gender", length = 1, comment = "성별 (일반 회원만)")
    private GenderCode gender;

    /* --- 회원 상태 --- */
    // @Convert(converter = UserStatusCode.UserStatusCodeConverter.class)
    @Column(name = "status_code", nullable = false, length = 10, comment = "계정 상태 (정상, 대기, 정지 등)")
    private UserStatusCode status;

    @Column(name = "suspended_reason", length = 200, comment = "이용 정지 사유 (정지 중일 때만)")
    private String suspendedReason;

    @Column(name = "suspended_at", comment = "이용 정지 일시 (정지 중일 때만)")
    private LocalDateTime suspendedAt;

    @Column(name = "suspended_until", comment = "이용 정지가 끝나는 일시 (NULL 이면 관리자가 풀 때까지)")
    private LocalDateTime suspendedUntil;

    @Column(name = "active_yn", nullable = false, length = 1, comment = "계정 활성화 여부")
    private YesNoCode isActive;

    /* --- 운영 및 성능용 필드 --- */
    @Column(name = "report_count", nullable = false, comment = "누적 신고 횟수")
    private Integer reportCount;   // 불량 이용자 필터링 용

    @Column(name = "last_login_at", comment = "마지막 로그인 일시")
    private LocalDateTime lastLoginAt;

    @Column(name = "withdrawn_at", comment = "탈퇴 일시")
    private LocalDateTime withdrawnAt; // 탈퇴 후 데이터 유지 기간 산정용

    @Builder.Default
    @Column(name = "signup_blocked_yn", nullable = false, length = 1, comment = "가입이 영구 반려되어 다시 가입할 수 없음")
    private YesNoCode signupBlocked = YesNoCode.NO;

    @Column(name = "purged_at", comment = "탈퇴 회원의 개인정보를 지운 일시")
    private LocalDateTime purgedAt;

    /* --- 동의 관련 컬럼 추가 --- */
    @Column(name = "terms_agreed_yn", nullable = false, length = 1, comment = "서비스 이용약관 동의 여부")
    private YesNoCode isTermsAgreed;

    @Column(name = "privacy_agreed_yn", nullable = false, length = 1, comment = "개인정보 수집 및 이용 동의 여부")
    private YesNoCode isPrivacyAgreed;

    @Column(name = "location_agreed_yn", nullable = false, length = 1, comment = "위치기반 서비스 이용 동의 여부")
    private YesNoCode isLocationAgreed;

    @Column(name = "marketing_agreed_yn", nullable = false, length = 1, comment = "마케팅 활용 동의 여부")
    private YesNoCode isMarketingAgreed;

    // --- 연관 관계 ---
    @OneToOne(mappedBy = "user", cascade = CascadeType.ALL)
    private UserPrivacyEntity privacy;

    // 프로필·사진 같은 예시 회원 항목은 여기서 참조하지 않는다. auth.member 쪽 엔티티가 이 계정을 가리킨다.


    /**
     * 일반 사용자 생성 메서드
     * 모든 주요 필드를 지정해 객체를 생성합니다.
     */
    public static UserEntity createUser(
            String uuid,
            String emailHash,
            String phoneNumberHash,
            String ciHash,
            String encodedPassword,
            LoginProviderCode loginProvider,
            UserRoleCode role,
            YesNoCode isTermsAgreed,
            YesNoCode isPrivacyAgreed,
            YesNoCode isLocationAgreed,
            YesNoCode isMarketingAgreed
    ) {
        return UserEntity.builder()
                .uuid(uuid)                                 // 고유 식별자(UUID)
                .emailHash(emailHash)                       // 이메일 검색용 해시
                .phoneNumberHash(phoneNumberHash)           // 전화번호 검색용 해시
                .ciHash(ciHash)                             // CI 검색용 해시
                .password(encodedPassword)                  // 암호화된 비밀번호
                .loginProvider(loginProvider)               // 가입 경로 (LOCAL, KAKAO 등)
                .role(role)                                 // 기본 권한: USER
                .status(UserStatusCode.NORMAL)              // 승인제를 켰으면 가입 처리에서 waitForApproval() 로 바꾼다
                .isActive(YesNoCode.YES)
                .reportCount(0)                             // 초기 신고 횟수: 0
                .isTermsAgreed(isTermsAgreed)               // 서비스 이용약관 동의
                .isPrivacyAgreed(isPrivacyAgreed)           // 개인정보 동의
                .isLocationAgreed(isLocationAgreed)         // 위치기반 서비스 동의 (소개팅 핵심)
                .isMarketingAgreed(isMarketingAgreed)       // 마케팅 동의
                .build();
    }

    /**
     * 소셜 로그인 사용자 생성 (비밀번호가 없는 경우를 위한 오버로딩)
     *
     * @param ciHash CI 해시. 제공자가 CI를 주지 않으면 null
     */
    public static UserEntity createSocialUser(
            String uuid,
            String emailHash,
            String phoneNumberHash,
            String ciHash,
            LoginProviderCode loginProvider,
            UserRoleCode role,
            YesNoCode isLocationAgreed
    ) {
        return UserEntity.createUser(
                uuid,
                emailHash,
                phoneNumberHash,
                ciHash,
                null, // 소셜 유저는 비밀번호 null 가능
                loginProvider,
                role,
                YesNoCode.YES,
                YesNoCode.YES,
                isLocationAgreed,
                YesNoCode.NO
        );
    }


    /**
     * 암호화한 개인정보를 계정에 연결한다. 계정을 저장하면 함께 저장된다.
     */
    public void registerPrivacy(UserAuthCommand.UserPrivacyCommand command) {
        this.privacy = UserPrivacyEntity.create(this, command);
    }

    /** 본인 확인 값을 넣는다. 가입할 때 한 번만 부른다 */
    public void registerIdentity(LocalDate birthDate, GenderCode gender) {
        this.birthDate = birthDate;
        this.gender = gender;
    }

    /**
     * [관리자용] 시스템 관리자에 의한 강제 계정 생성. 본인인증을 하지 않으므로 CI는 비워 둔다.
     * 아이디로 로그인하므로 이메일·휴대폰이 없다. 중복 금지 칸이라 계정마다 다른 값(admin:{uuid})을 넣는다.
     */
    public static UserEntity createAdminUser(
            String uuid,
            String loginId,
            String encodedPassword,
            UserRoleCode role
    ) {
        return UserEntity.builder()
                .uuid(uuid)
                .loginId(loginId)
                .emailHash(noContact(uuid))
                .phoneNumberHash(noContact(uuid))
                .password(encodedPassword)
                .loginProvider(LoginProviderCode.LOCAL)
                .role(role)
                .status(UserStatusCode.NORMAL)
                .isActive(YesNoCode.YES)
                .reportCount(0)
                .isTermsAgreed(YesNoCode.YES)
                .isPrivacyAgreed(YesNoCode.YES)
                .isLocationAgreed(YesNoCode.YES)
                .isMarketingAgreed(YesNoCode.NO)
                .build();
    }


    /** 이용 정지. 로그인 세션 삭제는 부르는 쪽이 함께 한다. 사유는 회원만 필수이고 관리자는 null 이다 */
    public void suspend(String reason, LocalDateTime now) {
        this.status = UserStatusCode.SUSPENDED;
        this.isActive = YesNoCode.NO;
        this.suspendedReason = reason;
        this.suspendedAt = now;
        this.suspendedUntil = null;
    }

    /** 기간이 있는 이용 정지. until 이 지나면 로그인할 때 또는 매시간 자동으로 풀린다 */
    public void suspendUntil(String reason, LocalDateTime now, LocalDateTime until) {
        suspend(reason, now);
        this.suspendedUntil = until;
    }

    public boolean isSuspensionExpired(LocalDateTime now) {
        return status == UserStatusCode.SUSPENDED && suspendedUntil != null && !suspendedUntil.isAfter(now);
    }

    /** 이용 정지 해제 */
    public void resume() {
        this.status = UserStatusCode.NORMAL;
        this.isActive = YesNoCode.YES;
        this.suspendedReason = null;
        this.suspendedAt = null;
        this.suspendedUntil = null;
    }

    /** 이메일·휴대폰이 없는 관리자의 중복 금지 칸에 넣는 값 */
    public static String noContact(String uuid) {
        return "admin:" + uuid;
    }

    /** 관리자 권한을 바꾼다. 부르는 쪽(AdminAccountService)이 세션을 지운다 */
    public void changeRole(UserRoleCode role) {
        this.role = role;
    }

    /** 아이디 없이 만든 예전 관리자에게 로그인 아이디를 붙인다 */
    public void assignLoginId(String loginId) {
        this.loginId = loginId;
    }

    @PrePersist
    public void prePersist() {
        // 회원 최초 생성시 사용자일경우 비활성, 관리자/매니저 일경우 활성
        if(this.role != UserRoleCode.USER) {
            this.isActive = YesNoCode.YES;
        }

        if(this.role == UserRoleCode.ADMIN) {
            this.status = UserStatusCode.NORMAL;
        }

        // 마지막 Login날짜 지금으로
        this.updateLastLogin();
    }

    /** 직접 로그인하지 않은 접속(토큰 재발급)을 기록한다 */
    public void recordAccess(LocalDateTime now) {
        this.lastLoginAt = now;
    }

    /**
     * 마지막 로그인 시간 갱신 (부하 방지를 위해 1시간 단위 업데이트 권장)
     */
    public void updateLastLogin() {
        // 마지막 로그인 기록이 1시간 이내라면 업데이트 생략
        if (this.lastLoginAt != null && this.lastLoginAt.isAfter(LocalDateTime.now().minusHours(1))) {
            return;
        }
        this.lastLoginAt = LocalDateTime.now();
    }

    /**
     * 비밀번호를 바꾼다 (인코딩한 값). 지금 비밀번호 확인은 부르는 쪽(UserAuthService.changePassword)이 한다
     */
    public void changePassword(String encodedPassword) {
        this.password = encodedPassword;
        this.passwordChangeRequired = YesNoCode.NO;
    }

    /** 자동으로 만든 초기 비밀번호를 넣는다. 본인이 바꾸기 전에는 로그인할 수 없다 */
    public void assignInitialPassword(String encodedPassword) {
        this.password = encodedPassword;
        this.passwordChangeRequired = YesNoCode.YES;
    }

    public boolean isPasswordChangeNeeded() {
        return this.passwordChangeRequired == YesNoCode.YES;
    }

    /**
     * 선택 약관(위치기반·마케팅) 동의를 바꾼다. 필수 약관은 철회할 수 없다 (철회하려면 탈퇴)
     */
    public void updateOptionalAgreements(YesNoCode isLocationAgreed, YesNoCode isMarketingAgreed) {
        this.isLocationAgreed = isLocationAgreed;
        this.isMarketingAgreed = isMarketingAgreed;
    }

    /**
     * 탈퇴: 상태만 바꾸고 개인정보는 purge 전까지 남는다 (로그인 불가)
     */
    public void withdraw(LocalDateTime now) {
        this.status = UserStatusCode.WITHDRAWN;
        this.isActive = YesNoCode.NO;
        this.withdrawnAt = now;
    }

    /**
     * 탈퇴 계정의 이메일·휴대폰·CI를 풀어 준다 (재가입 허용 기간이 지나 같은 정보로 다시 가입할 때).
     * 중복 금지 칸이라 회원마다 다른 값(released:{uuid})으로 바꾸고, CI는 비운다. 신고 횟수 같은 나머지 기록은 남는다.
     */
    public void releaseIdentity() {
        if (isSignupBlocked()) {
            return; // 영구 반려자는 해시를 남겨야 다시 가입하는 것을 막을 수 있다
        }
        String released = releasedValue();
        this.emailHash = released;
        this.phoneNumberHash = released;
        if (this.ciHash != null) {
            this.releasedCiHash = this.ciHash;
        }
        this.ciHash = null;
        if (this.privacy != null) {
            this.privacy.releaseIdentity(released);
        }
    }

    /**
     * 탈퇴 계정의 개인정보를 지운다. 되돌릴 수 없다. 개인정보 줄(tb_user_privacy)은 부르는 쪽이 지운다.
     * 이메일·휴대폰·CI 해시는 재가입을 막는 데 쓰므로 여기서 지우지 않는다 (releaseIdentity).
     */
    public void purge(LocalDateTime now) {
        this.password = null;
        this.birthDate = null;
        this.privacy = null;
        this.purgedAt = now;
    }

    public void changeSignupBlock(boolean blocked) {
        this.signupBlocked = blocked ? YesNoCode.YES : YesNoCode.NO;
    }

    public boolean isSignupBlocked() {
        return this.signupBlocked == YesNoCode.YES;
    }

    private String releasedValue() {
        return "released:" + this.uuid;
    }

    /** 이메일·휴대폰을 풀어 준 탈퇴 계정인지. true 면 개인정보의 이메일·휴대폰이 암호문이 아니라 복호화할 수 없다 */
    public boolean isIdentityReleased() {
        return releasedValue().equals(this.emailHash);
    }

    /** 가입 승인 대기. 로그인해서 프로필·사진을 올릴 수 있고, 다른 기능은 부르는 쪽이 막는다 */
    public void waitForApproval() {
        this.status = UserStatusCode.PENDING;
    }

    /** 가입 승인. 부르는 쪽(SignupApprovalService)이 세션을 지운다 */
    public void approveRegistration() {
        this.status = UserStatusCode.NORMAL;
        this.isActive = YesNoCode.YES;
    }
}
