package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.member.dto.v1.MemberSignupDto;
import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.auth.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.auth.service.UserAuthService;
import com.nova.anonymousplanet.messaging.schema.email.EmailSendEvent;
import com.nova.anonymousplanet.messaging.schema.email.InlineImage;
import com.nova.anonymousplanet.sample.email.MemberEmail;
import com.nova.anonymousplanet.sample.event.UserEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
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
 * 예시 회원가입: 공통 계정 만들기 → 예시 프로필 저장 → 가입 이벤트.
 * 한 트랜잭션이라 프로필 저장에 실패하면 계정도 만들어지지 않는다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-15      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
public class MemberSignupService {

    private final UserAuthService userAuthService;
    private final UserProfileRepository userProfileRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public void signup(MemberSignupDto.SignupRequest request) {
        // 1. 계정 (중복 검사, 암호화 포함)
        UserEntity user = userAuthService.register(request.toRegisterCommand());

        // 2. 예시 프로필. 사진·자기소개는 아직 저장하지 않는다. (toProfileImagesCommand, toIntroductionsCommand)
        userProfileRepository.save(UserProfileEntity.create(user, request.toProfileCommand()));

        // 3. 가입 완료 알림. 축하 메일은 이 이벤트를 받은 알림 서비스가 보낸다.
        //    Kafka 발행은 DB 저장이 확정된 뒤 UserEventProducer가 한다.
        eventPublisher.publishEvent(new UserEvent.Registered(user.getUuid(), request.email(), LocalDateTime.now()));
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
