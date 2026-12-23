package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.constant.VerificationPurposeCode;
import com.nova.anonymousplanet.auth.exception.verification.EmailNotVerifiedException;
import com.nova.anonymousplanet.auth.member.configuration.MemberSignupProperties;
import com.nova.anonymousplanet.auth.service.EmailVerificationService;
import com.nova.anonymousplanet.auth.service.UserAuthService;
import com.nova.anonymousplanet.messaging.producer.EmailEventProducer;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import com.nova.anonymousplanet.sample.email.MemberEmail;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;

import java.util.Map;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : SignupEmailService
 * author : Jinhong Min
 * date : 2026-12-23
 * description : 
 * 가입 이메일 인증: 인증번호 메일 → 번호 확인(확인증 발급) → 가입할 때 확인증 검사.
 * 확인증 검사는 nova.auth.signup.email-verification-required 를 켰을 때만 한다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-23      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
@EnableConfigurationProperties(MemberSignupProperties.class)
public class SignupEmailService {

    private static final VerificationPurposeCode PURPOSE = VerificationPurposeCode.SIGNUP;

    private final UserAuthService userAuthService;
    private final SignupLimitService signupLimitService;
    private final EmailVerificationService emailVerificationService;
    private final EmailEventProducer emailEventProducer;
    private final EncryptionProvider encryptionProvider;
    private final MemberSignupProperties properties;

    /** 인증번호 메일을 보낸다. 가입할 수 없는 이메일이거나 가입 자리가 없으면 메일을 보내지 않고 오류로 알린다 (409·403) */
    public void requestCode(String email) {
        signupLimitService.checkOpen();
        userAuthService.checkEmailAvailable(email);
        String code = emailVerificationService.issue(PURPOSE, hash(email));
        emailEventProducer.send(email, MemberEmail.VERIFY_CODE, Map.of("code", code));
    }

    /** 인증번호를 확인하고 확인증을 준다 */
    public String verify(String email, String code) {
        return emailVerificationService.confirm(PURPOSE, hash(email), code);
    }

    /** 가입하려는 이메일의 확인증이 맞는지 검사한다. 아니면 400(AUTH-400-10). 설정이 꺼져 있으면 검사하지 않는다 */
    public void checkVerified(String email, String ticket) {
        if (properties.emailVerificationRequired() && !emailVerificationService.isValidTicket(PURPOSE, hash(email), ticket)) {
            throw new EmailNotVerifiedException();
        }
    }

    /** 가입에 쓴 확인증을 버린다 */
    public void complete(String email) {
        if (properties.emailVerificationRequired()) {
            emailVerificationService.removeTicket(PURPOSE, hash(email));
        }
    }

    private String hash(String email) {
        return encryptionProvider.hashForSearch(email);
    }
}
