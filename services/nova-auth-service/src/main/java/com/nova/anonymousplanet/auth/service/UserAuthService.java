package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.dto.v1.UserAuthDto;
import com.nova.anonymousplanet.auth.dto.v1.TokenDto;
import com.nova.anonymousplanet.auth.dto.v1.command.UserAuthCommand;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.exception.auth.LoginFailedException;
import com.nova.anonymousplanet.auth.exception.user.DuplicateEmailException;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.messaging.schema.email.EmailSendEvent;
import com.nova.anonymousplanet.messaging.schema.email.InlineImage;
import com.nova.anonymousplanet.sample.email.MemberEmail;
import com.nova.anonymousplanet.sample.event.UserEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.annotation.Transactional;
import com.nova.anonymousplanet.core.constant.GenderCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

/*
  projectName : nova-api
  packageName : com.nova.anonymousplanet.auth.service
  fileName : AuthService
  author : Jinhong Min
  date : 2025-11-04
  description : 
  ==============================================
  DATE            AUTHOR          NOTE
  ----------------------------------------------
  2025-11-04      Jinhong Min      최초 생성
  ==============================================
 */

@Slf4j
@Service
@RequiredArgsConstructor
public class UserAuthService {

    private final UserRepository userRepository;
    private final TokenService tokenService;

    private final PasswordEncoder passwordEncoder;
    private final EncryptionProvider encryptionProvider;

    private final ApplicationEventPublisher eventPublisher;

    // 이메일 중복 검사 (저장된 email_hash와 같은 방식으로 해시해서 비교)
    @Transactional(readOnly = true)
    public void existsEmail(String email) {
        if(userRepository.existsByEmailHash(encryptionProvider.hashForSearch(email))) {
            throw new DuplicateEmailException();
        }
    }

    @Transactional
    public void signup(UserAuthDto.SignupRequest request) {
        // 1. 중복 검사 (CI 해시 또는 이메일 해시 기준)
        validateDuplicateUser(request);

        // 2. 회원가입 프로세스
        UserEntity user = persistUserWithRetry(request);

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

    /**
     * UUID 중복 예외 발생 시 재시도하는 로직
     */
    private UserEntity persistUserWithRetry(UserAuthDto.SignupRequest request){
        // 2. 데이터 암호화 및 해싱
        String emailHash = encryptionProvider.hashForSearch(request.email());
        String phoneHash = encryptionProvider.hashForSearch(request.phoneNumber());
        String ciHash = encryptionProvider.hashForSearch(request.ci()); // CI 해시 추가

        String encryptedEmail = encryptionProvider.encrypt(request.email());
        String encryptedPhoneNumber = encryptionProvider.encrypt(request.phoneNumber());
        String encryptedCi = encryptionProvider.encrypt(request.ci()); // CI 암호화 추가
        String encryptedName = encryptionProvider.encrypt(request.name()); // 이름
        String encryptedCity = encryptionProvider.encrypt(request.city()); // 주소(시,도)
        String encryptedDistrict = encryptionProvider.encrypt(request.district()); // 주소(시,구)

        String encodedPassword = passwordEncoder.encode(request.password());

        int retryCount = 0;
        while (retryCount < 3) {
            try {
                // 새로운 UUID 생성
                String uuid = UUID.randomUUID().toString();

                // UserEntity 생성
                UserEntity user = UserEntity.createUser(
                        uuid, emailHash, phoneHash, ciHash,
                        encodedPassword, request.loginProvider(), UserRoleCode.USER,
                        request.isTermsAgreed(), request.isPrivacyAgreed(),
                        request.isLocationAgreed(), request.isMarketingAgreed()
                );

                // 연관관계 Command객체 생성
                UserAuthCommand.UserPrivacyCommand userPrivacyCommand = request.toPrivacyCommand(encryptedEmail, encryptedPhoneNumber, encryptedCi, encryptedName, encryptedCity, encryptedDistrict);
                UserAuthCommand.UserProfileCommand userProfileCommand = request.toProfileCommand();
                List<UserAuthCommand.UserProfileImageCommand> userProfileImageCommands = request.toProfileImagesCommand();
                List<UserAuthCommand.UserIntroductionCommand> userIntroductionCommands  = request.toIntroductionsCommand();

                // 연관관계 객체 생성
                user.registerUserInfo(UserAuthCommand.UserSignupCommand.of(userPrivacyCommand, userProfileCommand, userProfileImageCommands, userIntroductionCommands));

                // 저장 시도
                userRepository.save(user);
                return user;
            } catch (DataIntegrityViolationException e) {
                // UUID 중복(Unique Constraint) 예외 발생 시
                if (e.getMessage().contains("user_uuid")) {
                    retryCount++;
                    log.warn("UUID 충돌 발생! 새 UUID로 재시도 중... ({}회)", retryCount);
                    continue; // 다시 루프를 돌아 새로운 UUID 생성 후 시도
                }
                throw e; // UUID 중복이 아닌 다른 제약조건 위반이면 그대로 예외 던짐
            }
        }
        throw new RuntimeException("고유 식별자 생성 한도 초과로 가입에 실패했습니다.");
    }

    private void validateDuplicateUser(UserAuthDto.SignupRequest request) {
        // CI 해시로 중복 가입 여부 체크 (본인인증 기반이므로 가장 확실함)
        String ciHash = encryptionProvider.hashForSearch(request.ci());

        // FIXME: Exception 캐치 안됨
        if (userRepository.existsByCiHash(ciHash)) {
            throw new DuplicateEmailException();
        }

        // 이메일 중복 체크
        String emailHash = encryptionProvider.hashForSearch(request.email());
        if (userRepository.existsByEmailHash(emailHash)) {
            throw new DuplicateEmailException();
        }
    }

    /**
     * 로그인 처리
     * - 사용자 검증
     * - Access / Refresh Token 발급
     * - Redis에 RefreshToken 상태 저장
     * - 마지막 로그인 일시 갱신 (계정 단위, 1시간 이내 재로그인은 갱신 생략)
     * - 응답: 이메일, 이름(복호화), 성별, 토큰 정보
     */
    @Transactional // 마지막 로그인 일시 갱신(쓰기) + privacy·profile 연관 엔티티 조회
    public UserAuthDto.LoginResponse login(UserAuthDto.LoginRequest request, String deviceId) {
        UserEntity user = userRepository.findByEmailHash(encryptionProvider.hashForSearch(request.email()))
            .orElseThrow(LoginFailedException::new);

        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new LoginFailedException().logContext("reason", "패스워드 불일치");
        }

        if(!user.getStatus().isLoginAllowed()) {
            throw new LoginFailedException()
                    .logContext("reason", "회원 상태가 로그인을 허용하지 않은 상태")
                    .logContext("status", user.getStatus());
        }

        // FIXME: 토큰 정보에 회원 구분값 넣기 userTypeCode
        TokenDto.IssueResponse token = tokenService.Issue(new TokenDto.IssueRequest(user.getId(), user.getUuid(), deviceId, user.getRole(), user.getStatus()));

        // 토큰 발급까지 성공한 로그인만 기록한다. (변경 감지로 트랜잭션 종료 시 UPDATE)
        user.updateLastLogin();

        // 이메일은 이메일 해시로 찾은 회원이므로 요청 값과 같다. 이름은 암호화되어 저장되어 있어 복호화한다.
        String name = user.getPrivacy() != null ? encryptionProvider.decrypt(user.getPrivacy().getName()) : null;
        GenderCode gender = user.getProfile() != null ? user.getProfile().getGender() : null;

        return new UserAuthDto.LoginResponse(request.email(), name, gender, token);
    }
}
