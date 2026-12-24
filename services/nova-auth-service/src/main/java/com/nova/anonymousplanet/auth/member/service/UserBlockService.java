package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.auth.member.dto.v1.BlockDto;
import com.nova.anonymousplanet.auth.member.entity.UserBlockEntity;
import com.nova.anonymousplanet.auth.member.repository.UserBlockRepository;
import com.nova.anonymousplanet.auth.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.exception.category.BadRequestException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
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
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public List<BlockDto.BlockResponse> getBlocks(Long userId) {
        return userBlockRepository.findBlocks(userId);
    }

    /** 이미 차단한 회원이면 아무것도 바꾸지 않는다 */
    @Transactional
    public void block(Long userId, String targetUuid) {
        userProfileRepository.findForUpdate(userId).orElseThrow(UserNotFoundException::new); // 동시에 두 번 눌러도 한 번만 저장
        UserEntity target = findMember(targetUuid);
        if (target.getId().equals(userId)) {
            throw new BadRequestException(AuthErrorCode.SELF_BLOCK);
        }
        if (!userBlockRepository.existsByUserIdAndTargetUserId(userId, target.getId())) {
            userBlockRepository.save(UserBlockEntity.create(userId, target.getId()));
        }
    }

    /** 차단하지 않은 회원이면 아무것도 바꾸지 않는다 */
    @Transactional
    public void unblock(Long userId, String targetUuid) {
        userBlockRepository.deleteByUserIdAndTargetUserId(userId, findMember(targetUuid).getId());
    }

    private UserEntity findMember(String userUuid) {
        return userRepository.findByUuid(userUuid)
                .filter(user -> user.getRole() == UserRoleCode.USER)
                .orElseThrow(UserNotFoundException::new);
    }
}
