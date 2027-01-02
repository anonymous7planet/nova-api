package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.core.exception.category.BadRequestException;
import com.nova.anonymousplanet.member.constant.MemberModeCode;
import com.nova.anonymousplanet.member.constant.NotificationTypeCode;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.member.exception.MemberErrorCode;
import com.nova.anonymousplanet.member.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.security.activity.AdminActivityContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.security.permission.AdminPermissions;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : AdminMemberModeService
 * author : Jinhong Min
 * date : 2027-01-02
 * description : 관리자가 회원의 모드를 끝낸다 (ADM-05). 관리자 이상.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-02      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminMemberModeService {

    private final UserProfileRepository userProfileRepository;
    private final NotificationService notificationService;
    private final Clock clock;

    /** 두 모드를 모두 끌 수는 없다. 소개팅/맞선을 끝내면 친구찾기가 켜진다 */
    @Transactional
    public void end(UserInfo operator, String userUuid, MemberModeCode mode) {
        AdminPermissions.requireAdmin(operator);
        UserProfileEntity profile = userProfileRepository.findByUserUuidForUpdate(userUuid).orElseThrow(UserNotFoundException::new);
        if (mode == MemberModeCode.FRIEND && !profile.isDatingEnabled()) {
            throw new BadRequestException(MemberErrorCode.MEMBER_MODE_REQUIRED);
        }
        AdminActivityContext.change(mode == MemberModeCode.FRIEND ? "친구찾기" : "소개팅/맞선", "이용", "끝냄");
        profile.endModeByAdmin(mode, LocalDateTime.now(clock));
        notificationService.notify(profile.getId(), NotificationTypeCode.MODE_ENDED, null, null, null);
        log.info("관리자가 모드 끝냄 userUuid={}, mode={}, operatorUuid={}", userUuid, mode, operator.userUuid());
    }
}
