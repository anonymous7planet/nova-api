package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.entity.UserStatusHistoryEntity;
import com.nova.anonymousplanet.auth.repository.UserStatusHistoryRepository;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : UserStatusHistoryService
 * author : Jinhong Min
 * date : 2027-01-01
 * description : 회원 상태가 바뀔 때마다 남긴다. 상태를 바꾸는 트랜잭션 안에서 부른다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-01      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
public class UserStatusHistoryService {

    private final UserStatusHistoryRepository repository;
    private final Clock clock;

    /** 상태가 그대로면 남기지 않는다. 지금 요청한 사람이 다른 관리자면 처리한 사람으로 남긴다 */
    public void record(UserEntity user, UserStatusCode from, String reason) {
        if (from == user.getStatus()) {
            return;
        }
        UserInfo operator = UserContext.getUserInfo();
        Long actor = operator != null && operator.isManagerOrAbove()
                ? operator.userId() : null;
        repository.save(new UserStatusHistoryEntity(user.getId(), from, user.getStatus(), reason, user.getId().equals(actor) ? null : actor, LocalDateTime.now(clock)));
    }

    public List<UserStatusHistoryEntity> find(Long userId) {
        return repository.findByUserIdOrderByIdDesc(userId);
    }
}
