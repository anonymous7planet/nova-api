package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.dto.v1.MemberAccountDto;
import com.nova.anonymousplanet.auth.service.MemberAccountService;
import com.nova.anonymousplanet.auth.member.dto.v1.MemberSignupDto;
import com.nova.anonymousplanet.messaging.schema.email.EmailSendEvent;
import com.nova.anonymousplanet.messaging.schema.email.InlineImage;
import com.nova.anonymousplanet.sample.email.MemberEmail;
import com.nova.anonymousplanet.sample.event.UserEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : MemberSignupService
 * author : Jinhong Min
 * date : 2026-12-15
 * description :
 * 회원가입 1단계: 나이·이메일 인증·가입 자리 확인 → 계정 만들기 → 가입 이벤트.
 * 프로필은 로그인한 뒤 따로 저장한다 (MemberProfileService.createProfile).
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-15      Jinhong Min      최초 생성
 * 2026-12-23      Jinhong Min      가입 이메일 인증 확인 추가
 * 2026-12-24      Jinhong Min      가입 인원 제한 추가
 * 2026-12-27      Jinhong Min      계정 만들기만 남기고 프로필 저장은 MemberProfileService 로 옮김
 * ==============================================
 */
@Service
@RequiredArgsConstructor
public class MemberSignupService {

    private final MemberAccountService memberAccountService;
    private final SignupAgePolicy signupAgePolicy;
    private final SignupEmailService signupEmailService;
    private final SignupLimitService signupLimitService;
    private final SignupApprovalService signupApprovalService;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * 회원가입: 계정만 만든다. 가입하면 바로 로그인할 수 있고, 프로필은 로그인한 뒤 저장한다 (MemberProfileService.createProfile).
     * 승인제를 켰으면 대기(PENDING), 아니면 정상(NORMAL) 상태다. 상태를 여기서 정해야 가입 직후 받는 토큰부터 대기 상태가 들어간다.
     * READ_COMMITTED: 가입 인원을 셀 때 방금 끝난 다른 사람의 가입까지 보이게 한다 (SignupLimitService 참고).
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void signup(MemberSignupDto.SignupRequest request) {
        // 나이. 가입할 수 없는 사람의 정보는 아무것도 처리하지 않는다
        signupAgePolicy.check(request.birthDate());

        // 이메일 인증 (설정을 켰을 때만)
        signupEmailService.checkVerified(request.email(), request.emailVerificationToken());

        // 가입 자리 확인. 여기서부터 저장이 끝날 때까지 다른 가입은 기다리므로 오래 걸리는 비밀번호 암호화(계정 만들기) 뒤에 둔다. 자리가 없으면 만든 계정도 취소된다
        MemberAccountDto.Created account = memberAccountService.register(request.toRegisterCommand());
        signupLimitService.checkAfterRegister(request.gender());

        if (signupApprovalService.isRequired()) {
            memberAccountService.waitForApproval(account.userId());
        }

        // 가입 완료 알림. 축하 메일은 이 이벤트를 받은 알림 서비스가 보낸다.
        // UserEventProducer가 회원과 같은 트랜잭션으로 Outbox에 저장하고, 저장이 확정된 뒤 Kafka로 보내진다.
        eventPublisher.publishEvent(new UserEvent.Registered(account.userUuid(), request.email(), LocalDateTime.now()));

        // 확인증 버리기. 앞에서 실패하면 남겨 두어, 고쳐서 다시 가입할 때 인증을 또 받지 않게 한다
        signupEmailService.complete(request.email());
    }

    /**
     * 가입 축하 메일 이벤트.
     * 템플릿이 쓰는 값(email)만 담는다. 가입 요청을 통째로 담으면 비밀번호·CI가 Kafka와 이메일 이력에 남는다.
     *
     * @deprecated 지금은 쓰지 않는다. 축하 메일은 알림 서비스가 회원가입 이벤트를 받아 보내므로, 이것까지 보내면 메일이 두 번 간다.
     *             본문 이미지(로고)를 넣는 예시로 남겨 둔다.
     */
    @Deprecated
    static EmailSendEvent welcomeEmail(String email) {
        return new EmailSendEvent(null, email, MemberEmail.WELCOME.getPath(), Map.of("email", email), null,
                List.of(new InlineImage("logo.png", "logo")));
    }
}
