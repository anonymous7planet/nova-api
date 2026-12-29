package com.nova.anonymousplanet.auth.signup.service;

import com.nova.anonymousplanet.auth.service.MemberAccountService;
import com.nova.anonymousplanet.auth.exception.user.SignupDailyLimitException;
import com.nova.anonymousplanet.auth.exception.user.SignupQuotaFullException;
import com.nova.anonymousplanet.auth.signup.dto.v1.SignupApprovalSettingDto;
import com.nova.anonymousplanet.auth.signup.dto.v1.SignupLimitDto;
import com.nova.anonymousplanet.auth.signup.entity.SignupLimitEntity;
import com.nova.anonymousplanet.auth.signup.repository.SignupLimitRepository;
import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.security.activity.AdminActivityContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.security.permission.AdminPermissions;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.signup.service
 * fileName : SignupLimitService
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 
 * 가입 인원 제한: 성별 정원과 하루 가입자 수. 값이 없으면 제한하지 않는다.
 * - 정원: 탈퇴하지 않은 회원을 센다. 정지 회원도 자리를 차지한다.
 * - 하루: 한국 시간 0시부터 가입한 사람을 센다. 탈퇴와 가입을 반복해 피하지 못하도록 탈퇴한 사람도 센다.
 * - 프로필이 있는 회원만 세므로 관리자 계정은 들어가지 않는다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * 2026-12-27      Jinhong Min      프로필이 아니라 계정을 기준으로 셈
 * 2026-12-27      Jinhong Min      성별 "기타" 정원 제거
 * ==============================================
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SignupLimitService {

    /** 하루의 기준 시간대. 서버 시간대와 관계없이 한국 시간 0시에 다시 센다 */
    private static final ZoneId DAY_ZONE = ZoneId.of("Asia/Seoul");

    private final SignupLimitRepository signupLimitRepository;
    private final MemberAccountService memberAccountService;
    private final Clock clock;

    /**
     * 가입할 자리를 확인한다. 없으면 409 (정원 AUTH-409-05, 하루 AUTH-409-06). 계정을 저장한 뒤 불러야 하며, 방금 저장한 자신은 빼고 센다.
     * 제한 줄을 잠그고 세므로, 부른 쪽은 계정을 저장한 트랜잭션에서 불러야 한다. 또 앞서 끝난 가입이 보이도록
     * READ_COMMITTED 트랜잭션에서 불러야 한다 (MySQL 기본값은 트랜잭션을 시작할 때의 인원수를 계속 보여 준다).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void checkAfterRegister(GenderCode gender) {
        SignupLimitEntity limit = signupLimitRepository.findForUpdate().orElseThrow(SignupLimitService::missingRow);
        if (limit.getMaxDaily() != null && countToday() - 1 >= limit.getMaxDaily()) {
            throw new SignupDailyLimitException();
        }
        Integer max = limit.maxOf(gender);
        if (max != null && countMembers(gender) - 1 >= max) {
            throw new SignupQuotaFullException();
        }
    }

    /** 누구도 가입할 수 없으면 409. 가입 인증 메일을 보내기 전에 불러, 가입하지 못할 사람에게 메일을 보내지 않는다 */
    @Transactional(readOnly = true)
    public void checkOpen() {
        SignupLimitEntity limit = find();
        if (isDailyFull(limit)) {
            throw new SignupDailyLimitException();
        }
        if (isGenderFull(limit, GenderCode.MALE) && isGenderFull(limit, GenderCode.FEMALE)) {
            throw new SignupQuotaFullException();
        }
    }

    /** 지금 가입할 수 있는지 (가입 화면 안내용). 실제 판단은 가입할 때 다시 한다 */
    @Transactional(readOnly = true)
    public SignupLimitDto.AvailabilityResponse getAvailability() {
        SignupLimitEntity limit = find();
        boolean daily = !isDailyFull(limit);
        return new SignupLimitDto.AvailabilityResponse(
                daily && !isGenderFull(limit, GenderCode.MALE),
                daily && !isGenderFull(limit, GenderCode.FEMALE),
                daily);
    }

    @Transactional(readOnly = true)
    public SignupLimitDto.LimitResponse getLimit() {
        return toResponse(find());
    }

    /** 제한을 통째로 바꾼다. 관리자 이상만 할 수 있다. 지금 인원보다 작게 줄여도 기존 회원은 그대로이고 새 가입만 막힌다 */
    @Transactional
    public SignupLimitDto.LimitResponse updateLimit(UserInfo operator, SignupLimitDto.UpdateRequest request) {
        AdminPermissions.requireAdmin(operator);
        SignupLimitEntity limit = signupLimitRepository.findForUpdate().orElseThrow(SignupLimitService::missingRow);
        AdminActivityContext.limitChange("남성 정원", limit.getMaxMale(), request.maxMale());
        AdminActivityContext.limitChange("여성 정원", limit.getMaxFemale(), request.maxFemale());
        AdminActivityContext.limitChange("하루 가입자 수", limit.getMaxDaily(), request.maxDaily());
        limit.change(request.maxMale(), request.maxFemale(), request.maxDaily());
        log.info("가입 인원 제한 변경 adminUuid={}, male={}, female={}, daily={}",
                operator.userUuid(), request.maxMale(), request.maxFemale(), request.maxDaily());
        return toResponse(limit);
    }

    @Transactional(readOnly = true)
    public boolean isApprovalRequired() {
        return find().isApprovalRequired();
    }

    @Transactional
    public SignupApprovalSettingDto.SettingResponse changeApprovalRequired(UserInfo operator, boolean required) {
        AdminPermissions.requireAdmin(operator);
        SignupLimitEntity limit = signupLimitRepository.findForUpdate().orElseThrow(SignupLimitService::missingRow);
        AdminActivityContext.change("가입 승인제", onOff(limit.isApprovalRequired()), onOff(required));
        limit.changeApprovalRequired(required);
        log.info("가입 승인제 변경 adminUuid={}, required={}", operator.userUuid(), required);
        return new SignupApprovalSettingDto.SettingResponse(required);
    }

    private static String onOff(boolean required) {
        return required ? "켜짐" : "꺼짐";
    }

    private SignupLimitDto.LimitResponse toResponse(SignupLimitEntity limit) {
        return new SignupLimitDto.LimitResponse(
                limit.getMaxMale(), limit.getMaxFemale(), limit.getMaxDaily(),
                countMembers(GenderCode.MALE), countMembers(GenderCode.FEMALE), countToday());
    }

    private boolean isGenderFull(SignupLimitEntity limit, GenderCode gender) {
        Integer max = limit.maxOf(gender);
        return max != null && countMembers(gender) >= max;
    }

    private boolean isDailyFull(SignupLimitEntity limit) {
        return limit.getMaxDaily() != null && countToday() >= limit.getMaxDaily();
    }

    private long countMembers(GenderCode gender) {
        return memberAccountService.countMembers(gender);
    }

    private long countToday() {
        // 가입 일시(created_at)는 서버 시간대로 저장되므로, 한국 시간 0시를 서버 시간대로 바꿔 비교한다
        LocalDateTime startOfDay = LocalDate.now(clock.withZone(DAY_ZONE)).atStartOfDay(DAY_ZONE)
                .withZoneSameInstant(clock.getZone()).toLocalDateTime();
        return memberAccountService.countSignupsSince(startOfDay);
    }

    private SignupLimitEntity find() {
        return signupLimitRepository.findById(SignupLimitEntity.ID).orElseThrow(SignupLimitService::missingRow);
    }

    private static IllegalStateException missingRow() {
        return new IllegalStateException("tb_signup_limit 에 id = 1 줄이 없습니다. Flyway V5 가 만든 줄을 지우지 않았는지 확인하세요.");
    }
}
