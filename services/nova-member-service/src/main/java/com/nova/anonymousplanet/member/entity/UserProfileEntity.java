package com.nova.anonymousplanet.member.entity;

import com.nova.anonymousplanet.member.exception.MemberErrorCode;
import com.nova.anonymousplanet.core.exception.category.BadRequestException;
import com.nova.anonymousplanet.client.account.AccountInternalDto;
import org.springframework.data.domain.Persistable;
import com.nova.anonymousplanet.member.constant.MemberModeCode;
import com.nova.anonymousplanet.member.constant.SignupApprovalCode;
import com.nova.anonymousplanet.member.dto.v1.MemberProfileDto;
import com.nova.anonymousplanet.member.dto.v1.command.MemberCommand;
import com.nova.anonymousplanet.core.constant.*;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.persistence.common.BaseEntity;
import com.nova.anonymousplanet.sample.constant.BloodTypeCode;
import com.nova.anonymousplanet.sample.constant.BodyTypeCode;
import com.nova.anonymousplanet.sample.constant.EducationLevelCode;
import com.nova.anonymousplanet.sample.constant.IncomeRangeCode;
import com.nova.anonymousplanet.sample.constant.JobCategoryCode;
import com.nova.anonymousplanet.sample.constant.MaritalStatusCode;
import com.nova.anonymousplanet.sample.constant.MarriagePlanCode;
import com.nova.anonymousplanet.sample.constant.MbtiCode;
import com.nova.anonymousplanet.sample.constant.ReligionCode;
import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import com.nova.anonymousplanet.sample.constant.SiblingOrderCode;
import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.DynamicUpdate;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.entity
 * fileName : UserProfileEntity
 * author : Jinhong Min
 * date : 2025-11-25
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-11-25      Jinhong Min      최초 생성
 * 2026-12-14      Jinhong Min      Hibernate @Comment(폐기 예정) → JPA 표준 @Column(comment) 로 변경
 * ==============================================
 */
@Entity
@DynamicUpdate // 바뀐 칸만 저장한다. 회원이 프로필을 고치는 사이에 관리자가 승인·반려한 값을 옛 값으로 덮어쓰지 않게 한다
@Table(name = "tb_user_profile", indexes = {
        @Index(name = "idx_user_profile_status", columnList = "account_status_code"),
        @Index(name = "idx_user_profile_last_login", columnList = "last_login_at"),
        @Index(name = "idx_user_profile_joined_at", columnList = "joined_at"),
        @Index(name = "idx_user_profile_report_count", columnList = "report_count"),
        @Index(name = "idx_user_profile_city_hash", columnList = "city_hash")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserProfileEntity extends BaseEntity implements Persistable<Long>, Serializable {

    @Id
    @Column(name = "user_id", comment = "회원 ID (계정 번호와 같다)")
    private Long id;

    // --- 계정 사본 (V42). 원본은 tb_user, tb_user_privacy 이고 AccountEventConsumer 가 맞춘다. 조회할 때는 이 값을 쓴다 ---
    @Column(name = "user_uuid", nullable = false, unique = true, updatable = false, length = 40, comment = "외부 노출용 고유 식별값 (계정 사본)")
    private String userUuid;

    @Column(name = "account_status_code", nullable = false, length = 10, comment = "계정 상태 (계정 사본)")
    private UserStatusCode accountStatus;

    @Column(name = "status_changed_at", comment = "마지막으로 반영한 상태 변경 시각. 옛 메시지를 버릴 때 쓴다")
    private Instant statusChangedAt;

    @Column(name = "address_changed_at", comment = "마지막으로 반영한 사는 곳 변경 시각. 옛 메시지를 버릴 때 쓴다")
    private Instant addressChangedAt;

    @Column(name = "last_login_at", comment = "마지막 로그인 일시 (계정 사본)")
    private LocalDateTime lastLoginAt;

    @Column(name = "joined_at", comment = "가입 일시 (계정 사본)")
    private LocalDateTime joinedAt;

    @Column(name = "withdrawn_at", comment = "탈퇴 일시 (계정 사본)")
    private LocalDateTime withdrawnAt;

    @Column(name = "report_count", nullable = false, comment = "누적 신고 횟수 (계정 사본)")
    private Integer reportCount;

    @Column(name = "city", comment = "거주 시/도(암호화, 계정 사본). 개인정보를 지운 회원만 NULL")
    private String city;

    @Column(name = "city_hash", length = 100, comment = "거주 시/도 해시 (검색용, 계정 사본)")
    private String cityHash;

    @Column(name = "district", comment = "거주 구/군(암호화, 계정 사본)")
    private String district;

    // 가장 긴 코드는 MATCH_PENDING(13자)
    @Column(name = "service_mode_code", nullable = false, length = 20, comment = "서비스 이용 단계 (소개팅, 맞선 등)")
    private ServiceModeCode serviceMode;

    @Column(name = "nickname", length = 20, unique = true, comment = "닉네임 (중복 불가)")
    private String nickname;

    @Column(length = 1, comment = "성별")
    private GenderCode gender;

    @Column(length = 4, comment = "MBTI")
    private MbtiCode mbti;

    @Column(length = 3, comment = "혈액형 (Rh+ / Rh- 포함)")
    private BloodTypeCode bloodType;

    @Column(precision = 5, scale = 2, comment = "키(cm)")
    // precision 5, scale 2는 총 5자리 중 소수점 2자리까지 허용 (예: 182.34)
    private BigDecimal height;

    @Column(comment = "생년월일")
    private LocalDate birthDate;

    // --- 학력 상세 (개선) ---
    @Column(comment = "최종 학력 수준")
    private EducationLevelCode educationLevel; // 고졸, 대졸 등

    @Column(comment = "출신 초등학교")
    private String elementarySchool;

    @Column(comment = "출신 중학교")
    private String middleSchool;

    @Column(comment = "출신 고등학교")
    private String highSchool;

    @Column(comment = "출신 대학교")
    private String university;

    @Column(comment = "전공")
    private String major;



    // --- 공개를 고르는 항목 (V5) ---
    @Column(name = "company_name", length = 100, comment = "회사명")
    private String companyName;

    @Column(name = "company_public_yn", nullable = false, length = 1, comment = "회사명 공개 여부")
    private YesNoCode companyPublic;

    @Column(name = "kindergarten", length = 100, comment = "출신 유치원")
    private String kindergarten;

    @Column(name = "graduate_school", length = 100, comment = "출신 대학원")
    private String graduateSchool;

    @Column(name = "graduate_major", length = 100, comment = "대학원 전공")
    private String graduateMajor;

    @Column(name = "school_public_yn", nullable = false, length = 1, comment = "유치원~대학원 공개 여부")
    private YesNoCode schoolPublic;

    // --- 직업 및 종교 ---
    @Column(comment = "직업군")
    private JobCategoryCode jobCategory;

    @Column(comment = "상세 직업/직장")
    private String jobDetail;

    @Column(comment = "종교")
    private ReligionCode religion;

    @Column(comment = "흡연 여부")
    private YesNoCode isSmoker;

    @Column(comment = "일일 흡연량 (개비)")
    private Integer smokingAmount; // 안 피우면 0

    @Column(comment = "담배 종류")
    private String smokeType;   // 연초, 전자담배 등

    @Column(comment = "음주 여부")
    private YesNoCode isDrinker;

    @Column(comment = "주량 (병/회)")
    private Double drinkingAmount; // 0.5병, 1.5병 등 소수점 허용을 위해 Double

    @Column(comment = "선호 주종")
    private String drinkingType; // 소주, 맥주, 와인 등

    // --- 맞선 항목 (V3) ---
    @Column(name = "body_type", length = 20, comment = "체형")
    private BodyTypeCode bodyType;

    @Column(name = "income_range", length = 20, comment = "연소득 구간")
    private IncomeRangeCode incomeRange;

    @Column(name = "marital_status", length = 20, comment = "결혼 경험 (미혼, 돌싱)")
    private MaritalStatusCode maritalStatus;

    @Column(name = "has_children", length = 1, comment = "자녀 유무 (Y/N)")
    private YesNoCode hasChildren;

    @Column(name = "marriage_plan", length = 20, comment = "희망 결혼 시기")
    private MarriagePlanCode marriagePlan;

    @Column(name = "sibling_order", length = 20, comment = "형제 관계")
    private SiblingOrderCode siblingOrder;

    @Column(name = "selected_mode", length = 20, comment = "회원이 고른 서비스 (고르지 않았으면 NULL)")
    private ServiceModeCode selectedMode;

    // --- 소개팅 승인 (V4) ---
    @Column(name = "dating_approved_at", comment = "소개팅 승인 일시. 승인받지 않았으면 null")
    private LocalDateTime datingApprovedAt;

    @Column(name = "match_approved_at", comment = "맞선 승인 일시. 승인받지 않았으면 null")
    private LocalDateTime matchApprovedAt;

    @Column(name = "dating_ended_at", comment = "소개팅을 끈 일시. 켜져 있으면 null")
    private LocalDateTime datingEndedAt;

    // --- 모드 (V38) ---
    @Column(name = "friend_enabled_yn", nullable = false, length = 1, comment = "친구찾기 모드 사용 여부")
    private YesNoCode friendEnabled;

    @Column(name = "dating_enabled_yn", nullable = false, length = 1, comment = "소개팅/맞선 모드 사용 여부")
    private YesNoCode datingEnabled;

    // --- 가입 승인 (V21) ---
    @Column(name = "rejected_reason", length = 200, comment = "가입 반려 사유 (반려 중일 때만)")
    private String rejectedReason;

    @Column(name = "rejected_at", comment = "가입 반려 일시 (반려 중일 때만)")
    private LocalDateTime rejectedAt;


    @Column(name = "last_access_at", comment = "마지막 접속 일시")
    private LocalDateTime lastAccessAt;

    @Column(name = "inactive_notice_day", nullable = false, comment = "마지막으로 보낸 미접속 안내")
    private int inactiveNoticeDay;

    @Column(name = "inactive_warned_at", comment = "23일 안내를 보낸 일시")
    private LocalDateTime inactiveWarnedAt;

    @Column(name = "dormant_at", comment = "휴면이 된 일시")
    private LocalDateTime dormantAt;

    @PrePersist
    void startAccess() {
        if (lastAccessAt == null) {
            lastAccessAt = LocalDateTime.now();
        }
    }

    /** 미접속 안내를 보냈다 */
    public void noticedInactive(int day, LocalDateTime now) {
        this.inactiveNoticeDay = day;
        if (day == 23) {
            this.inactiveWarnedAt = now;
        }
    }

    /** 30일 미접속: 소개팅·맞선을 끝내고, 일반회원은 휴면이 된다. 맞선은 다시 하려면 새로 심사받는다 */
    public void expireInactive(LocalDateTime now) {
        if (isDatingEnabled()) {
            if (serviceMode == ServiceModeCode.MATCH) {
                this.matchApprovedAt = null;
            }
            stopDating(now);
        } else {
            this.dormantAt = now;
        }
        noticedInactive(30, now);
    }

    /**
     * 정적 팩토리 메서드 (Command 객체를 받아 생성)
     */
    public static UserProfileEntity create(AccountInternalDto.ProfileSource account, MemberCommand.UserProfileCommand command) {
        UserProfileEntity profile = new UserProfileEntity();
        profile.id = account.userId();
        profile.copyAccount(account);
        profile.serviceMode = ServiceModeCode.DATE; // 가입 처리에서 selectMode() 로 나이에 맞게, 승인제를 켰으면 waitForApproval() 로 바꾼다
        profile.friendEnabled = YesNoCode.YES; // 가입하면 바로 친구찾기를 쓴다. 소개팅/맞선은 회원이 켠다
        profile.datingEnabled = YesNoCode.NO;
        profile.changeCompany(command.companyName(), command.companyPublic());
        profile.changeSchoolExtras(command.kindergarten(), command.graduateSchool(), command.graduateMajor(), command.schoolPublic());
        profile.nickname = command.nickname();
        profile.gender = command.gender();
        profile.birthDate = command.birthDate();
        profile.height = command.height();
        profile.mbti = command.mbti();
        profile.bloodType = command.bloodType();

        // 학력 정보 매핑
        profile.educationLevel = command.educationLevel();
        profile.elementarySchool = command.elementarySchool();
        profile.middleSchool = command.middleSchool();
        profile.highSchool = command.highSchool();
        profile.university = command.university();
        profile.major = command.major();

        // 직업 및 종교
        profile.jobCategory = command.jobCategory();
        profile.jobDetail = command.jobDetail();
        profile.religion = command.religion();

        // 음주/흡연
        profile.isSmoker = command.isSmoker();
        profile.smokingAmount = command.smokingAmount() != null ? command.smokingAmount() : 0;
        profile.smokeType = command.smokeType();
        profile.isDrinker = command.isDrinker();
        profile.drinkingAmount = command.drinkingAmount() != null ? command.drinkingAmount() : 0.0;
        profile.drinkingType = command.drinkingType();

        // 맞선 항목
        profile.bodyType = command.bodyType();
        profile.incomeRange = command.incomeRange();
        profile.maritalStatus = command.maritalStatus();
        profile.hasChildren = command.hasChildren();
        profile.marriagePlan = command.marriagePlan();
        profile.siblingOrder = command.siblingOrder();

        return profile;
    }

    /** 가입할 때 계정 값을 처음 복사한다. 그 뒤에는 바뀐 값만 AccountEventConsumer 가 맞춘다 */
    private void copyAccount(AccountInternalDto.ProfileSource account) {
        this.userUuid = account.userUuid();
        this.accountStatus = account.status();
        this.lastLoginAt = account.lastLoginAt();
        this.joinedAt = account.createdAt();
        this.reportCount = 0;
        this.city = account.city();
        this.cityHash = account.cityHash();
        this.district = account.district();
    }

    /** 번호를 직접 넣으므로, 저장한 적이 있는지는 생성 일시로 구분한다 (없으면 저장할 때 조회를 한 번 더 한다) */
    @Override
    public boolean isNew() {
        return getCreatedAt() == null;
    }

    /** 탈퇴하고 기간이 지나 개인정보를 지운 회원인지 */
    public boolean isPurged() {
        return city == null;
    }

    /**
     * 프로필 수정. 생년월일·성별·서비스 모드는 바꾸지 않는다 (본인인증 값, 관리 절차로 바뀌는 값)
     */
    public void update(MemberCommand.UserProfileCommand command) {
        this.nickname = command.nickname();
        this.height = command.height();
        this.mbti = command.mbti();
        this.bloodType = command.bloodType();

        this.educationLevel = command.educationLevel();
        this.elementarySchool = command.elementarySchool();
        this.middleSchool = command.middleSchool();
        this.highSchool = command.highSchool();
        this.university = command.university();
        this.major = command.major();

        this.jobCategory = command.jobCategory();
        this.jobDetail = command.jobDetail();
        this.religion = command.religion();

        this.isSmoker = command.isSmoker();
        this.smokingAmount = command.smokingAmount() != null ? command.smokingAmount() : 0;
        this.smokeType = command.smokeType();
        this.isDrinker = command.isDrinker();
        this.drinkingAmount = command.drinkingAmount() != null ? command.drinkingAmount() : 0.0;
        this.drinkingType = command.drinkingType();

        this.bodyType = command.bodyType();
        this.incomeRange = command.incomeRange();
        this.maritalStatus = command.maritalStatus();
        this.hasChildren = command.hasChildren();
        this.marriagePlan = command.marriagePlan();
        this.siblingOrder = command.siblingOrder();
        changeCompany(command.companyName(), command.companyPublic());
        changeSchoolExtras(command.kindergarten(), command.graduateSchool(), command.graduateMajor(), command.schoolPublic());
    }

    /** 회사명이 없으면 공개할 수 없다 */
    private void changeCompany(String name, YesNoCode isPublic) {
        this.companyName = name == null || name.isBlank() ? null : name.trim();
        if (isPublic == YesNoCode.YES && this.companyName == null) {
            throw new BadRequestException(MemberErrorCode.COMPANY_NAME_REQUIRED);
        }
        this.companyPublic = isPublic == YesNoCode.YES ? YesNoCode.YES : YesNoCode.NO;
    }

    private void changeSchoolExtras(String kindergarten, String graduateSchool, String graduateMajor, YesNoCode isPublic) {
        this.kindergarten = kindergarten;
        this.graduateSchool = graduateSchool;
        this.graduateMajor = graduateMajor;
        this.schoolPublic = isPublic == YesNoCode.YES ? YesNoCode.YES : YesNoCode.NO;
    }

    public void changeNickname(String nickname) {
        this.nickname = nickname;
    }

    /** 외모·성향 묶음 수정 */
    public void changeAppearance(MemberProfileDto.AppearanceGroup group) {
        this.height = group.height();
        this.bodyType = group.bodyType();
        this.mbti = group.mbti();
        this.bloodType = group.bloodType();
    }

    /** 직업·소득 묶음 수정 */
    public void changeJob(MemberProfileDto.JobGroup group) {
        this.jobCategory = group.jobCategory();
        this.jobDetail = group.jobDetail();
        changeCompany(group.companyName(), group.companyPublic());
        this.incomeRange = group.incomeRange();
    }

    /** 생활 습관 묶음 수정 */
    public void changeLifestyle(MemberProfileDto.LifestyleGroup group) {
        this.isSmoker = group.isSmoker();
        this.smokingAmount = group.smokingAmount() != null ? group.smokingAmount() : 0;
        this.smokeType = group.smokeType();
        this.isDrinker = group.isDrinker();
        this.drinkingAmount = group.drinkingAmount() != null ? group.drinkingAmount() : 0.0;
        this.drinkingType = group.drinkingType();
        this.religion = group.religion();
    }

    /** 학력 묶음 수정 */
    public void changeEducation(MemberProfileDto.EducationGroup group) {
        this.educationLevel = group.educationLevel();
        this.elementarySchool = group.elementarySchool();
        this.middleSchool = group.middleSchool();
        this.highSchool = group.highSchool();
        this.university = group.university();
        this.major = group.major();
        changeSchoolExtras(group.kindergarten(), group.graduateSchool(), group.graduateMajor(), group.schoolPublic());
    }

    /** 결혼·가족 묶음 수정 */
    public void changeFamily(MemberProfileDto.FamilyGroup group) {
        this.maritalStatus = group.maritalStatus();
        this.hasChildren = group.hasChildren();
        this.marriagePlan = group.marriagePlan();
        this.siblingOrder = group.siblingOrder();
    }

    /** 가입 승인 대기로 시작한다. 계정 상태(MemberAccountService.waitForApproval)와 함께 부른다 */
    public void waitForApproval() {
        this.serviceMode = ServiceModeCode.NONE;
        this.accountStatus = UserStatusCode.PENDING;
    }

    /** 회원이 고른 값(없으면 null)과 실제로 쓸 서비스. 승인 대기 중이면 고른 값만 적고 승인할 때 적용한다 */
    public void selectMode(ServiceModeCode selected, ServiceModeCode resolved) {
        this.selectedMode = selected;
        if (this.serviceMode != ServiceModeCode.NONE) {
            this.serviceMode = resolved;
        }
    }

    /** 모드 켜기·끄기. 쓰는 서비스(소개팅·맞선)와 승인 상태는 그대로다 */
    /** 종료 뒤 이 기간 안에는 심사 없이 다시 켠다 (F-05) */
    private static final int DATING_RESUME_MONTHS = 6;

    /** 심사 없이 소개팅을 켤 수 있는지 */
    public boolean canUseDating(LocalDateTime now) {
        return datingApprovedAt != null && (datingEndedAt == null || datingEndedAt.plusMonths(DATING_RESUME_MONTHS).isAfter(now));
    }

    /** 소개팅 신청 승인: 소개팅을 고른 상태로 모드를 켠다 */
    public void approveDating(LocalDateTime now) {
        this.datingApprovedAt = now;
        selectMode(ServiceModeCode.DATE, ServiceModeCode.DATE);
        changeMode(MemberModeCode.DATING, true);
    }

    public boolean isMatchApproved() {
        return matchApprovedAt != null;
    }

    /** 맞선 승인 기록만 남긴다 */
    public void markMatchApproved(LocalDateTime now) {
        this.matchApprovedAt = now;
    }

    /** 맞선 신청 승인: 맞선을 고른 상태로 모드를 켠다. 보증금(F-07)이 생기면 납부 뒤에 켠다 */
    public void approveMatch(LocalDateTime now) {
        markMatchApproved(now);
        selectMode(ServiceModeCode.MATCH, ServiceModeCode.MATCH);
        changeMode(MemberModeCode.DATING, true);
    }

    /** 관리자가 모드를 끝낸다. 소개팅/맞선은 승인도 거둬 다시 하려면 새로 신청한다 */
    public void endModeByAdmin(MemberModeCode mode, LocalDateTime now) {
        if (mode == MemberModeCode.FRIEND) {
            changeMode(MemberModeCode.FRIEND, false);
            return;
        }
        stopDating(now);
        this.datingApprovedAt = null;
        this.matchApprovedAt = null;
    }

    /** 소개팅을 멈춘다(맞선 신청, 만 31세). 친구찾기는 켠다 */
    public void stopDating(LocalDateTime now) {
        if (isDatingEnabled()) {
            endDating(now);
            changeMode(MemberModeCode.DATING, false);
        }
        changeMode(MemberModeCode.FRIEND, true);
    }

    public void endDating(LocalDateTime now) {
        this.datingEndedAt = now;
    }

    public void changeMode(MemberModeCode mode, boolean enabled) {
        if (mode == MemberModeCode.DATING && enabled) {
            this.datingEndedAt = null;
        }
        YesNoCode value = enabled ? YesNoCode.YES : YesNoCode.NO;
        switch (mode) {
            case FRIEND -> this.friendEnabled = value;
            case DATING -> this.datingEnabled = value;
        }
    }

    public boolean isFriendEnabled() {
        return friendEnabled == YesNoCode.YES;
    }

    public boolean isDatingEnabled() {
        return datingEnabled == YesNoCode.YES;
    }

    /** 관리자에게 보여 줄 이용 서비스. 소개팅/맞선을 켜지 않은 회원은 null. MemberSpecifications 의 검색 조건과 같은 기준 */
    public ServiceModeCode getUsedServiceMode() {
        return serviceMode == ServiceModeCode.NONE || isDatingEnabled() ? serviceMode : null;
    }

    /** 가입 승인. 나이와 고른 값에 맞는 서비스로 시작한다. 계정 승인(MemberAccountService.approveRegistration)과 함께 부른다 */
    public void approve(ServiceModeCode mode) {
        this.serviceMode = mode;
        this.accountStatus = UserStatusCode.NORMAL;
        clearRejection();
    }

    /** 가입 반려. 계정은 대기 상태 그대로라, 고쳐서 다시 신청할 수 있다 */
    public void reject(String reason, LocalDateTime now) {
        this.rejectedReason = reason;
        this.rejectedAt = now;
    }

    /** 반려를 지우고 승인 대기로 돌아간다 (다시 신청) */
    public void clearRejection() {
        this.rejectedReason = null;
        this.rejectedAt = null;
    }

    /** 탈퇴 회원의 프로필을 비운다. 되돌릴 수 없다. 누구인지 알 수 없는 성별·서비스·모드와 계정 기록(상태, 일시, 신고 횟수)만 남긴다. 칸을 추가하면 여기에도 넣는다 */
    public void purge() {
        this.nickname = null;
        this.mbti = null;
        this.bloodType = null;
        this.birthDate = null;
        this.educationLevel = null;
        this.elementarySchool = null;
        this.middleSchool = null;
        this.highSchool = null;
        this.university = null;
        this.major = null;
        this.companyName = null;
        this.companyPublic = YesNoCode.NO;
        this.kindergarten = null;
        this.graduateSchool = null;
        this.graduateMajor = null;
        this.schoolPublic = YesNoCode.NO;
        this.jobCategory = null;
        this.jobDetail = null;
        this.religion = null;
        this.isSmoker = null;
        this.smokingAmount = null;
        this.smokeType = null;
        this.isDrinker = null;
        this.drinkingAmount = null;
        this.drinkingType = null;
        this.bodyType = null;
        this.incomeRange = null;
        this.maritalStatus = null;
        this.hasChildren = null;
        this.marriagePlan = null;
        this.siblingOrder = null;
        this.selectedMode = null;
        this.datingApprovedAt = null;
        this.matchApprovedAt = null;
        this.datingEndedAt = null;
        this.rejectedReason = null;
        this.rejectedAt = null;
        this.city = null;
        this.cityHash = null;
        this.district = null;
        this.height = null;
    }

    public SignupApprovalCode getApproval() {
        if (accountStatus != UserStatusCode.PENDING) {
            return SignupApprovalCode.APPROVED;
        }
        return rejectedAt == null ? SignupApprovalCode.WAITING : SignupApprovalCode.REJECTED;
    }

    /**
     * 맞선 모드 가입 신청 시
     */
    public void applyForMatchMode() {
        if (this.serviceMode == ServiceModeCode.DATE) {
            this.serviceMode = ServiceModeCode.MATCH_PENDING;
        }
    }

    /**
     * 맞선 모드 최종 승인 시
     */
    public void approveMatchMode() {
        this.serviceMode = ServiceModeCode.MATCH;
    }
}
