package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.configuration.properties.WithdrawalProperties;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.exception.user.RejoinRestrictedException;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : RejoinPolicy
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 탈퇴한 계정과 같은 이메일·휴대폰·CI로 다시 가입할 수 있는지 판단한다 (nova.auth.withdrawal.rejoin-after)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
@Component
@RequiredArgsConstructor
@EnableConfigurationProperties(WithdrawalProperties.class)
public class RejoinPolicy {

    private final WithdrawalProperties properties;
    private final Clock clock;

    /**
     * 다시 가입할 수 없으면 403 (AUTH-403-01).
     * 기간을 정하지 않았거나(기본), 탈퇴 일시가 없거나, 아직 기간이 지나지 않았으면 막는다.
     */
    public void checkCanRejoin(UserEntity withdrawn) {
        if (withdrawn.isSignupBlocked() || properties.rejoinAfter() == null || withdrawn.getWithdrawnAt() == null) {
            throw new RejoinRestrictedException();
        }
        LocalDateTime rejoinableAt = withdrawn.getWithdrawnAt().plus(properties.rejoinAfter());
        if (LocalDateTime.now(clock).isBefore(rejoinableAt)) {
            throw new RejoinRestrictedException(rejoinableAt);
        }
    }
}
