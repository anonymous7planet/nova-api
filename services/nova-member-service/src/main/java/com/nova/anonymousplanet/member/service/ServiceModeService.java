package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.core.exception.category.ConflictException;
import java.time.LocalDateTime;
import com.nova.anonymousplanet.member.exception.MemberErrorCode;
import com.nova.anonymousplanet.member.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.member.configuration.ServiceModeProperties;
import com.nova.anonymousplanet.member.dto.v1.ServiceModeDto;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.core.exception.category.BadRequestException;
import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : ServiceModeService
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 나이에 따라 소개팅(DATE)과 맞선(MATCH)을 나눈다. 같은 서비스를 쓰는 회원끼리만 소개한다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Service
@RequiredArgsConstructor
@EnableConfigurationProperties(ServiceModeProperties.class)
public class ServiceModeService {

    private static final ZoneId DAY_ZONE = ZoneId.of("Asia/Seoul");

    private final ServiceModeProperties properties;
    private final UserProfileRepository userProfileRepository;
    private final DatingItemService datingItemService;
    private final Clock clock;

    /** 이 나이에 쓸 수 있는 서비스. 생년월일이 없으면 소개팅만 */
    public List<ServiceModeCode> selectable(LocalDate birthDate) {
        int age = birthDate == null ? 0 : Period.between(birthDate, today()).getYears();
        if (age < properties.matchFrom()) {
            return List.of(ServiceModeCode.DATE);
        }
        return age < properties.matchOnlyFrom() ? List.of(ServiceModeCode.DATE, ServiceModeCode.MATCH) : List.of(ServiceModeCode.MATCH);
    }

    /** 이 회원이 쓸 서비스. 고른 값이 나이에 맞지 않거나 고르지 않았으면 쓸 수 있는 첫 번째 */
    public ServiceModeCode resolve(LocalDate birthDate, ServiceModeCode selected) {
        List<ServiceModeCode> selectable = selectable(birthDate);
        return selected != null && selectable.contains(selected) ? selected : selectable.getFirst();
    }

    /** 나이에 맞지 않는 서비스를 골랐으면 400. 고르지 않은 것은 괜찮다 */
    public void check(LocalDate birthDate, ServiceModeCode selected) {
        if (selected != null && !selectable(birthDate).contains(selected)) {
            throw new BadRequestException(MemberErrorCode.SERVICE_MODE_NOT_SELECTABLE);
        }
    }

    /** 승인 대기 회원은 승인된 뒤에 쓸 서비스가 나온다 */
    @Transactional(readOnly = true)
    public ServiceModeDto.ServiceModeResponse get(Long userId) {
        return toResponse(userProfileRepository.findById(userId).orElseThrow(UserNotFoundException::new));
    }

    @Transactional
    public ServiceModeDto.ServiceModeResponse change(Long userId, ServiceModeCode selected) {
        UserProfileEntity profile = userProfileRepository.findForUpdate(userId).orElseThrow(UserNotFoundException::new);
        check(profile.getBirthDate(), selected);
        if (profile.isDatingEnabled() && profile.getServiceMode() != ServiceModeCode.NONE && profile.getServiceMode() != selected) {
            datingItemService.requireComplete(profile, selected); // 쓰고 있는 서비스를 바꿀 때만. 꺼져 있으면 켤 때 검사한다
        }
        ServiceModeCode resolved = resolve(profile.getBirthDate(), selected);
        if (profile.isDatingEnabled() && resolved == ServiceModeCode.DATE && profile.getServiceMode() != ServiceModeCode.DATE
                && !profile.canUseDating(LocalDateTime.now(clock))) {
            throw new ConflictException(MemberErrorCode.DATING_APPLICATION_REQUIRED); // 맞선으로 켠 뒤 소개팅으로 바꾸는 우회를 막는다
        }
        profile.selectMode(selected, resolved);
        return toResponse(profile);
    }

    /**
     * 생일이 지나 나이 구간이 바뀐 회원을 옮긴다. 둘 다 쓸 수 있는 나이는 그대로 둔다.
     * 서버가 시작될 때도 해서, 이 기능 전에 가입한 회원과 나이 설정을 바꾼 경우까지 맞춘다. 여러 번 해도 결과가 같다.
     */
    @Scheduled(cron = "0 1 0 * * *", zone = "Asia/Seoul")
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void moveByAge() {
        LocalDate today = today();
        int toMatch = userProfileRepository.moveToMatch(today.minusYears(properties.matchOnlyFrom()));
        int toDate = userProfileRepository.moveToDate(today.minusYears(properties.matchFrom()));
        if (toMatch + toDate > 0) {
            log.info("나이에 맞게 서비스 변경 toMatch={}, toDate={}", toMatch, toDate);
        }
    }

    private ServiceModeDto.ServiceModeResponse toResponse(UserProfileEntity profile) {
        return new ServiceModeDto.ServiceModeResponse(
                resolve(profile.getBirthDate(), profile.getSelectedMode()), selectable(profile.getBirthDate()));
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(DAY_ZONE));
    }
}
