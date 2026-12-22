package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.dto.v1.UserAuthDto;
import com.nova.anonymousplanet.auth.dto.v1.TokenDto;
import com.nova.anonymousplanet.auth.dto.v1.command.UserAuthCommand;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.exception.auth.LoginFailedException;
import com.nova.anonymousplanet.auth.dto.v1.AccountDto;
import com.nova.anonymousplanet.auth.exception.token.NotFoundTokenException;
import com.nova.anonymousplanet.auth.exception.user.CurrentPasswordMismatchException;
import com.nova.anonymousplanet.auth.exception.user.DuplicateEmailException;
import com.nova.anonymousplanet.auth.exception.user.SameAsOldPasswordException;
import com.nova.anonymousplanet.auth.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.core.constant.LoginProviderCode;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.transaction.annotation.Transactional;
import com.nova.anonymousplanet.core.constant.GenderCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : UserAuthService
 * author : Jinhong Min
 * date : 2025-11-04
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-11-04      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserAuthService {

    private final UserRepository userRepository;
    private final TokenService tokenService;
    private final LoginAttemptService loginAttemptService;

    private final PasswordEncoder passwordEncoder;
    private final EncryptionProvider encryptionProvider;

    /** 예시 회원 항목을 빼면 구현이 없을 수 있다 */
    private final ObjectProvider<LoginProfileProvider> loginProfileProvider;

    /** 없는 이메일일 때 비교할 가짜 해시. 처음 쓸 때 한 번 만든다 (비밀번호 비교와 같은 시간이 걸리도록 같은 인코더로) */
    private volatile String dummyPasswordHash;

    private String dummyPasswordHash() {
        String hash = dummyPasswordHash;
        if (hash == null) {
            hash = passwordEncoder.encode(UUID.randomUUID().toString());
            dummyPasswordHash = hash;
        }
        return hash;
    }

    // 이메일 중복 검사 (저장된 email_hash와 같은 방식으로 해시해서 비교)
    @Transactional(readOnly = true)
    public void existsEmail(String email) {
        if(userRepository.existsByEmailHash(encryptionProvider.hashForSearch(email))) {
            throw new DuplicateEmailException();
        }
    }

    /**
     * 이메일·비밀번호 계정 만들기(로그인 제공자 LOCAL): 중복 검사 → 비밀번호·개인정보 암호화 → 저장.
     * 가입 API는 이 메서드를 부르고, 프로필 같은 서비스별 항목은 부르는 쪽이 같은 트랜잭션에서 저장한다. (예: MemberSignupService)
     */
    @Transactional
    public UserEntity register(UserAuthCommand.RegisterCommand command) {
        // 중복 검사 (CI 해시 또는 이메일 해시 기준)
        validateDuplicateUser(command);
        return persistUserWithRetry(command);
    }

    /**
     * UUID 중복 예외 발생 시 재시도하는 로직
     */
    private UserEntity persistUserWithRetry(UserAuthCommand.RegisterCommand command){
        // 2. 데이터 암호화 및 해싱
        String emailHash = encryptionProvider.hashForSearch(command.email());
        String phoneHash = encryptionProvider.hashForSearch(command.phoneNumber());
        String ci = ciOrNull(command);
        String ciHash = encryptionProvider.hashForSearch(ci); // CI 해시 (없으면 null)

        String encryptedEmail = encryptionProvider.encrypt(command.email());
        String encryptedPhoneNumber = encryptionProvider.encrypt(command.phoneNumber());
        String encryptedCi = encryptionProvider.encrypt(ci); // CI 암호화 (없으면 null)
        String encryptedName = encryptionProvider.encrypt(command.name()); // 이름
        String encryptedCity = encryptionProvider.encrypt(command.city()); // 주소(시,도)
        String encryptedDistrict = encryptionProvider.encrypt(command.district()); // 주소(시,구)

        String encodedPassword = passwordEncoder.encode(command.password());

        int retryCount = 0;
        while (retryCount < 3) {
            try {
                // 새로운 UUID 생성
                String uuid = UUID.randomUUID().toString();

                // UserEntity 생성
                UserEntity user = UserEntity.createUser(
                        uuid, emailHash, phoneHash, ciHash,
                        encodedPassword, LoginProviderCode.LOCAL, UserRoleCode.USER,
                        command.isTermsAgreed(), command.isPrivacyAgreed(),
                        command.isLocationAgreed(), command.isMarketingAgreed()
                );

                // 암호화한 개인정보 연결
                user.registerPrivacy(new UserAuthCommand.UserPrivacyCommand(
                        encryptedEmail, encryptedPhoneNumber, encryptedCi, encryptedName, encryptedCity, encryptedDistrict));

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

    /** 빈 CI는 없는 것으로 본다. 빈 문자의 해시가 저장되면 다음 사람이 중복으로 막힌다 */
    private static String ciOrNull(UserAuthCommand.RegisterCommand command) {
        return command.ci() == null || command.ci().isBlank() ? null : command.ci();
    }

    private void validateDuplicateUser(UserAuthCommand.RegisterCommand command) {
        // CI 해시로 중복 가입 여부 체크 (본인인증 기반이므로 가장 확실함)
        // CI가 없으면 건너뛴다. null로 조회하면 CI 없는 다른 계정을 찾아 중복으로 잘못 판단한다.
        String ci = ciOrNull(command);

        if (ci != null && userRepository.existsByCiHash(encryptionProvider.hashForSearch(ci))) {
            throw new DuplicateEmailException();
        }

        // 이메일 중복 체크
        String emailHash = encryptionProvider.hashForSearch(command.email());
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
        String emailHash = encryptionProvider.hashForSearch(request.email());
        // 1. 잠긴 이메일이면 비밀번호를 비교하지 않는다 (없는 이메일도 똑같이 잠긴다)
        loginAttemptService.checkNotLocked(emailHash);

        // 2. 없는 이메일·비밀번호 없는 계정(소셜)도 가짜 해시와 비교해 응답 시간을 맞춘다 (응답 속도로 가입 여부를 알 수 없게)
        Optional<UserEntity> found = userRepository.findByEmailHash(emailHash);
        String encodedPassword = found.map(UserEntity::getPassword).orElse(null);
        boolean matches = passwordEncoder.matches(request.password(), encodedPassword != null ? encodedPassword : dummyPasswordHash());
        if (found.isEmpty() || encodedPassword == null || !matches) {
            boolean locked = loginAttemptService.recordFailure(emailHash);
            throw new LoginFailedException()
                    .logContext("reason", found.isEmpty() ? "회원 없음" : "패스워드 불일치")
                    .logContext("locked", locked);
        }
        loginAttemptService.recordSuccess(emailHash);
        UserEntity user = found.get();

        if(!user.getStatus().isLoginAllowed()) {
            throw new LoginFailedException()
                    .logContext("reason", "회원 상태가 로그인을 허용하지 않은 상태")
                    .logContext("status", user.getStatus());
        }

        return issueLogin(user, request.email(), deviceId);
    }

    /**
     * 가입 직후 로그인. 가입 API가 가입 트랜잭션을 끝낸 뒤 부른다 (가입 응답에 토큰을 담아 다시 로그인하지 않아도 되게).
     * 비밀번호는 방금 가입 요청에서 받았으므로 다시 비교하지 않는다.
     */
    @Transactional
    public UserAuthDto.LoginResponse loginAfterSignup(String email, String deviceId) {
        UserEntity user = userRepository.findByEmailHash(encryptionProvider.hashForSearch(email))
            .orElseThrow(LoginFailedException::new);

        if (!user.getStatus().isLoginAllowed()) {
            throw new LoginFailedException()
                    .logContext("reason", "회원 상태가 로그인을 허용하지 않은 상태")
                    .logContext("status", user.getStatus());
        }
        return issueLogin(user, email, deviceId);
    }

    /**
     * 비밀번호 변경: 지금 비밀번호 확인 → 새 비밀번호 저장 → 모든 기기 로그아웃 → 지금 기기에 새 토큰 발급.
     * 지금 비밀번호가 틀리면 로그인 실패처럼 횟수를 세고, 잠겨 있으면 423 이다 (비밀번호 맞히기 공격 방지).
     * 비밀번호가 없는 계정(소셜 가입)은 바꿀 비밀번호가 없으므로 지금 비밀번호가 틀린 것으로 본다.
     */
    @Transactional
    public UserAuthDto.LoginResponse changePassword(Long userId, AccountDto.PasswordChangeRequest request, String deviceId) {
        UserEntity user = findUser(userId);
        loginAttemptService.checkNotLocked(user.getEmailHash());

        if (user.getPassword() == null || !passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            loginAttemptService.recordFailure(user.getEmailHash());
            throw new CurrentPasswordMismatchException();
        }
        loginAttemptService.recordSuccess(user.getEmailHash());
        if (passwordEncoder.matches(request.newPassword(), user.getPassword())) {
            throw new SameAsOldPasswordException();
        }

        user.changePassword(passwordEncoder.encode(request.newPassword()));
        // 다른 기기(비밀번호를 알아낸 사람일 수도 있다)는 모두 로그아웃하고, 지금 기기는 새 토큰으로 로그인을 이어 간다
        tokenService.logoutAll(user.getUuid());
        return issueLogin(user, encryptionProvider.decrypt(user.getPrivacy().getEmail()), deviceId);
    }

    /**
     * 선택 약관(위치기반·마케팅) 동의 변경
     */
    @Transactional
    public AccountDto.AgreementsResponse updateAgreements(Long userId, AccountDto.AgreementsUpdateRequest request) {
        UserEntity user = findUser(userId);
        user.updateOptionalAgreements(request.isLocationAgreed(), request.isMarketingAgreed());
        return agreements(user);
    }

    /**
     * 사는 곳 변경 (암호화해서 저장). 프로필 수정(예시 회원)이 같은 트랜잭션에서 부른다
     */
    @Transactional
    public void changeAddress(Long userId, String city, String district) {
        findUser(userId).getPrivacy().changeAddress(encryptionProvider.encrypt(city), encryptionProvider.encrypt(district));
    }

    /**
     * 계정 정보 (복호화). 본인 정보 보기용
     */
    @Transactional(readOnly = true)
    public AccountDto.AccountResponse getAccount(Long userId) {
        UserEntity user = findUser(userId);
        var privacy = user.getPrivacy();
        return new AccountDto.AccountResponse(
                user.getUuid(),
                encryptionProvider.decrypt(privacy.getEmail()),
                encryptionProvider.decrypt(privacy.getName()),
                encryptionProvider.decrypt(privacy.getPhoneNumber()),
                encryptionProvider.decrypt(privacy.getCity()),
                encryptionProvider.decrypt(privacy.getDistrict()),
                user.getLoginProvider(),
                agreements(user));
    }

    private static AccountDto.AgreementsResponse agreements(UserEntity user) {
        return new AccountDto.AgreementsResponse(user.getIsTermsAgreed(), user.getIsPrivacyAgreed(),
                user.getIsLocationAgreed(), user.getIsMarketingAgreed());
    }

    /** 로그인한 회원. 회원 ID가 없으면 게이트웨이를 거치지 않았거나 로그인 정보가 없는 것이다 (401) */
    private UserEntity findUser(Long userId) {
        if (userId == null) {
            throw new NotFoundTokenException();
        }
        return userRepository.findById(userId).orElseThrow(UserNotFoundException::new);
    }

    /** 토큰 발급 + 마지막 로그인 일시 갱신 + 응답 만들기 (로그인·가입 직후 로그인 공통) */
    private UserAuthDto.LoginResponse issueLogin(UserEntity user, String email, String deviceId) {
        TokenDto.IssueResponse token = tokenService.Issue(new TokenDto.IssueRequest(user.getId(), user.getUuid(), deviceId, user.getRole(), user.getStatus()));

        // 토큰 발급까지 성공한 로그인만 기록한다. (변경 감지로 트랜잭션 종료 시 UPDATE)
        user.updateLastLogin();

        // 이메일은 이메일 해시로 찾은 회원이므로 요청 값과 같다. 이름은 암호화되어 저장되어 있어 복호화한다.
        String name = user.getPrivacy() != null ? encryptionProvider.decrypt(user.getPrivacy().getName()) : null;
        // 성별은 예시 프로필에 있다. 제공하는 쪽(auth.member)이 없으면 비운다.
        LoginProfileProvider profileProvider = loginProfileProvider.getIfAvailable();
        GenderCode gender = profileProvider != null ? profileProvider.findGender(user.getId()) : null;

        return new UserAuthDto.LoginResponse(email, name, gender, token);
    }
}
