package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.constant.VerificationPurposeCode;
import com.nova.anonymousplanet.auth.dto.v1.PasswordResetDto;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.exception.user.SameAsOldPasswordException;
import com.nova.anonymousplanet.auth.exception.verification.ExpiredVerificationCodeException;
import com.nova.anonymousplanet.auth.messaging.AuthEmail;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.messaging.producer.EmailEventProducer;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.Optional;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : PasswordResetService
 * author : Jinhong Min
 * date : 2026-12-23
 * description : 
 * 비밀번호 찾기: 이메일로 인증번호를 받아 새 비밀번호를 정한다.
 * - 일반 회원(USER)만 쓸 수 있다. 관리자와 비밀번호가 없는 계정(소셜 가입)에는 메일을 보내지 않는다.
 * - 메일을 보내지 않는 경우에도 응답은 같다 (가입 여부를 알려 주지 않는다).
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-23      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PasswordResetService {

    private static final VerificationPurposeCode PURPOSE = VerificationPurposeCode.PASSWORD_RESET;

    private final UserRepository userRepository;
    private final EmailVerificationService emailVerificationService;
    private final LoginAttemptService loginAttemptService;
    private final TokenService tokenService;
    private final EmailEventProducer emailEventProducer;
    private final PasswordEncoder passwordEncoder;
    private final EncryptionProvider encryptionProvider;

    /**
     * 인증번호 요청. 요청 횟수는 없는 이메일도 똑같이 센다.
     */
    @Transactional(readOnly = true)
    public void requestCode(PasswordResetDto.CodeRequest request) {
        String emailHash = encryptionProvider.hashForSearch(request.email());
        String code = emailVerificationService.issue(PURPOSE, emailHash);

        findResettable(emailHash).ifPresentOrElse(
                user -> emailEventProducer.send(encryptionProvider.decrypt(user.getPrivacy().getEmail()), AuthEmail.PASSWORD_RESET_CODE,
                        Map.of("code", code, "expireMinutes", emailVerificationService.expireMinutes())),
                () -> log.info("비밀번호 찾기: 대상 계정이 아니라 메일을 보내지 않음"));
    }

    /**
     * 새 비밀번호 저장: 인증번호 확인 → 저장 → 인증번호 버리기 → 로그인 잠금 풀기 → 모든 기기 로그아웃.
     * 새 비밀번호가 예전과 같으면 인증번호를 버리지 않는다 (메일을 다시 받지 않고 고쳐서 보낼 수 있게).
     */
    @Transactional
    public void reset(PasswordResetDto.ResetRequest request) {
        String emailHash = encryptionProvider.hashForSearch(request.email());
        emailVerificationService.verify(PURPOSE, emailHash, request.code());

        // 메일을 보내지 않은 계정인데 번호를 우연히 맞힌 경우. 다른 오류와 구분되지 않게 만료로 답한다
        UserEntity user = findResettable(emailHash).orElseThrow(ExpiredVerificationCodeException::new);
        if (passwordEncoder.matches(request.newPassword(), user.getPassword())) {
            throw new SameAsOldPasswordException();
        }

        emailVerificationService.consume(PURPOSE, emailHash);
        user.changePassword(passwordEncoder.encode(request.newPassword()));
        loginAttemptService.unlock(emailHash);
        tokenService.logoutAll(user.getUuid());
        log.info("비밀번호 찾기로 비밀번호 변경 userUuid={}", user.getUuid());
    }

    private Optional<UserEntity> findResettable(String emailHash) {
        return userRepository.findByEmailHash(emailHash)
                .filter(user -> user.getRole() == UserRoleCode.USER)
                .filter(user -> user.getStatus().isLoginAllowed())
                .filter(user -> user.getPassword() != null);
    }
}
