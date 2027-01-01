package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.core.exception.category.BadRequestException;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import com.nova.anonymousplanet.security.activity.AdminActivityContext;
import com.nova.anonymousplanet.security.permission.AdminPermissions;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.auth.messaging.AuthEmail;
import com.nova.anonymousplanet.messaging.producer.EmailEventProducer;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Map;
import java.util.UUID;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : MemberPasswordResetService
 * author : Jinhong Min
 * date : 2027-01-01
 * description : 관리자가 회원 비밀번호를 쓸 수 없게 만든다. 관리자는 비밀번호를 정하거나 볼 수 없고, 회원이 비밀번호 찾기로 새로 정한다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-01      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MemberPasswordResetService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final EncryptionProvider encryptionProvider;
    private final LoginAttemptService loginAttemptService;
    private final TokenService tokenService;
    private final EmailEventProducer emailEventProducer;

    @Transactional
    public void reset(UserInfo operator, String userUuid, String reason) {
        AdminPermissions.requireAdmin(operator);
        UserEntity user = userRepository.findByUuid(userUuid)
                .filter(target -> target.getRole() == UserRoleCode.USER && target.getStatus().isLoginAllowed())
                .orElseThrow(UserNotFoundException::new);
        if (user.getPassword() == null) {
            throw new BadRequestException(AuthErrorCode.NO_PASSWORD_ACCOUNT);
        }
        AdminActivityContext.change("비밀번호 초기화 사유", null, reason.trim());
        // 아무도 모르는 값으로 바꾼다. null 로 두면 비밀번호 찾기 대상에서 빠진다
        user.changePassword(passwordEncoder.encode(UUID.randomUUID().toString()));
        loginAttemptService.unlock(user.getEmailHash());
        tokenService.logoutAll(user.getUuid());
        emailEventProducer.send(encryptionProvider.decrypt(user.getPrivacy().getEmail()), AuthEmail.PASSWORD_RESET_BY_ADMIN, Map.of());
        log.info("회원 비밀번호 초기화 userUuid={}, operatorUuid={}", userUuid, operator.userUuid());
    }
}
