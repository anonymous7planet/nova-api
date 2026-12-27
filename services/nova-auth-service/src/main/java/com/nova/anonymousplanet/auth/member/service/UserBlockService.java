package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.auth.member.dto.v1.BlockDto;
import com.nova.anonymousplanet.auth.member.entity.UserBlockEntity;
import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.auth.member.repository.UserBlockRepository;
import com.nova.anonymousplanet.auth.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.core.exception.category.BadRequestException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : UserBlockService
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 회원 차단. 차단한 사실은 상대에게 알리지 않는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
public class UserBlockService {

    private final UserBlockRepository userBlockRepository;
    private final UserProfileRepository userProfileRepository;
    private final FriendService friendService;

    @Transactional(readOnly = true)
    public List<BlockDto.BlockResponse> getBlocks(Long userId) {
        return userBlockRepository.findBlocks(userId);
    }

    /** 친구와 대기 중인 친구 요청은 끝난다. 이미 차단한 회원이면 그대로 둔다 */
    @Transactional(isolation = Isolation.READ_COMMITTED) // 두 회원을 잠근 뒤에 방금 끝난 다른 변경까지 보이게 한다
    public void block(Long userId, String targetUuid) {
        Long targetId = findMember(targetUuid);
        if (targetId.equals(userId)) {
            throw new BadRequestException(AuthErrorCode.SELF_BLOCK);
        }
        List<Long> locked = userProfileRepository.findAllForUpdate(List.of(userId, targetId)).stream().map(UserProfileEntity::getId).toList();
        if (!locked.contains(userId)) {
            throw new UserNotFoundException(); // 프로필이 없는 계정(관리자)
        }
        friendService.separate(userId, targetId);
        if (!userBlockRepository.existsByUserIdAndTargetUserId(userId, targetId)) {
            userBlockRepository.save(UserBlockEntity.create(userId, targetId));
        }
    }

    /** 차단하지 않은 회원이면 아무것도 바꾸지 않는다 */
    @Transactional
    public void unblock(Long userId, String targetUuid) {
        userBlockRepository.deleteByUserIdAndTargetUserId(userId, findMember(targetUuid));
    }

    private Long findMember(String userUuid) {
        return userProfileRepository.findIdByUserUuid(userUuid).orElseThrow(UserNotFoundException::new);
    }
}
