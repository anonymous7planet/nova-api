package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.member.repository.UserSpecialtyRepository;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import com.nova.anonymousplanet.client.account.AccountInternalDto;
import com.nova.anonymousplanet.client.account.AccountInternalClient;
import com.nova.anonymousplanet.member.configuration.properties.WithdrawalProperties;
import com.nova.anonymousplanet.member.constant.SanctionTypeCode;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.member.entity.UserProfileImageEntity;
import com.nova.anonymousplanet.member.repository.UserHobbyRepository;
import com.nova.anonymousplanet.member.repository.UserIntroductionRepository;
import com.nova.anonymousplanet.member.repository.UserProfileImageRepository;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.member.repository.WithdrawnMemberRepository;
import com.nova.anonymousplanet.member.storage.FileStorage;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : WithdrawnMemberPurgeService
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 탈퇴하고 정한 기간이 지난 회원의 개인정보 삭제
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@EnableConfigurationProperties(WithdrawalProperties.class)
@Service
@RequiredArgsConstructor
public class WithdrawnMemberPurgeService {

    private final WithdrawnMemberRepository withdrawnMemberRepository;
    private final AccountInternalClient accountClient;
    private final UserProfileRepository userProfileRepository;
    private final UserProfileImageRepository userProfileImageRepository;
    private final com.nova.anonymousplanet.member.repository.MemberApplicationRepository memberApplicationRepository;
    private final UserHobbyRepository userHobbyRepository;
    private final UserSpecialtyRepository userSpecialtyRepository;
    private final UserIntroductionRepository userIntroductionRepository;
    private final FileStorage fileStorage;
    private final EntityManager entityManager;
    private final WithdrawalProperties properties;
    private final Clock clock;

    /** 처리할 회원 번호. 앞에서 처리한 번호(afterId) 다음부터 준다. 기간을 정하지 않았으면 없다 */
    @Transactional(readOnly = true)
    public List<Long> findTargets(Long afterId, int size) {
        if (properties.purgeAfter() == null) {
            return List.of();
        }
        LocalDateTime now = LocalDateTime.now(clock);
        List<Long> held = withdrawnMemberRepository.findSanctionedUserIds(UserStatusCode.WITHDRAWN, SanctionTypeCode.PERMANENT, pointsSince(now));
        return accountClient.findPurgeTargets(new AccountInternalDto.PurgeTargetRequest(afterId, now.minus(properties.purgeAfter()), held, size)).userIds();
    }

    /**
     * 한 회원을 처리한다. 하나라도 실패하면 모두 취소되어 다음 날 처음부터 다시 한다. 되돌릴 수 없다.
     * 1. 이름·연락처·프로필·사진·채팅·알림·문의·설문 답변·관리자 메모를 지운다. 신고와 제재 기록은 남긴다
     * 2. 유효한 제재가 없으면 이메일·휴대폰·CI 해시도 지운다. 있으면 다시 가입해 제재를 피하지 못하게 남겨 두었다가, 제재가 끝나면 지운다
     */
    @Transactional
    public void purge(Long userId) {
        LocalDateTime now = LocalDateTime.now(clock);
        userProfileRepository.findForUpdate(userId); // 같은 회원을 동시에 처리하지 않는다. 프로필이 없는 계정도 있다
        AccountInternalDto.State account = accountClient.getState(userId);
        if (properties.purgeAfter() == null || account.role() != UserRoleCode.USER || account.status() != UserStatusCode.WITHDRAWN
                || account.withdrawnAt() == null || !account.withdrawnAt().isBefore(now.minus(properties.purgeAfter()))) {
            throw new IllegalStateException("개인정보를 지울 수 있는 탈퇴 회원이 아닙니다: " + userId);
        }
        List<String> files = account.purgedAt() == null ? erase(userId, now) : List.of();
        boolean held = withdrawnMemberRepository.hasActiveSanction(userId, SanctionTypeCode.PERMANENT, pointsSince(now));
        entityManager.flush();
        // 계정 변경은 마지막에. 제재가 남아 있지 않으면 재가입을 막던 해시도 지운다
        accountClient.purge(userId, new AccountInternalDto.PurgeRequest(now.minus(properties.purgeAfter()), !held));
        entityManager.flush();
        // 파일은 되돌릴 수 없으므로 DB 가 모두 성공한 뒤 마지막에 지운다. 이미 없는 파일은 그냥 넘어간다
        files.forEach(fileStorage::delete);
        log.info("탈퇴 회원 개인정보 삭제 userUuid={}, files={}, identityReleased={}", account.userUuid(), files.size(), !held);
    }

    /** @return 지울 파일 */
    private List<String> erase(Long userId, LocalDateTime now) {
        List<UserProfileImageEntity> images = userProfileImageRepository.findByUserIdOrderBySortOrderAsc(userId);
        List<String> files = new ArrayList<>(images.stream().map(UserProfileImageEntity::getImageUrl).toList());
        userProfileImageRepository.deleteAll(images);
        memberApplicationRepository.findByUserIdAndPhotoKeysNotNull(userId).forEach(application -> {
            application.keptPhotos().stream().filter(key -> !files.contains(key)).forEach(files::add);
            application.keepPhotos(null);
        });
        userProfileRepository.findForUpdate(userId).ifPresent(UserProfileEntity::purge); // 잠가야 그 사이에 관리자가 새 메모를 쓰지 못한다
        userHobbyRepository.deleteAllByUserId(userId);
        userSpecialtyRepository.deleteAllByUserId(userId);
        userIntroductionRepository.deleteAllByUserId(userId);
        withdrawnMemberRepository.deleteIdeal(userId);
        withdrawnMemberRepository.deleteSurveyAnswers(userId);
        withdrawnMemberRepository.deleteNotifications(userId);
        withdrawnMemberRepository.deleteAccessDays(userId);
        withdrawnMemberRepository.deleteNotificationSetting(userId);
        withdrawnMemberRepository.deleteMemos(userId);
        withdrawnMemberRepository.clearMatchingReasons(userId);

        files.addAll(withdrawnMemberRepository.findInquiryFileKeys(userId));
        withdrawnMemberRepository.deleteInquiryFiles(userId); // 문의를 먼저 지우면 어느 파일인지 찾을 수 없다
        withdrawnMemberRepository.deleteInquiries(userId);

        // 탈퇴한 회원의 채팅방은 상대도 볼 수 없으므로 통째로 지운다
        List<Long> roomIds = withdrawnMemberRepository.findRoomIds(userId);
        if (!roomIds.isEmpty()) {
            files.addAll(withdrawnMemberRepository.findChatImageKeys(roomIds));
            withdrawnMemberRepository.deleteMessages(roomIds);
            withdrawnMemberRepository.deleteRooms(roomIds);
        }
        return files;
    }

    private static LocalDateTime pointsSince(LocalDateTime now) {
        return now.minusYears(SanctionPolicy.POINT_YEARS);
    }
}
