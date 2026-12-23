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
import com.nova.anonymousplanet.auth.exception.user.DuplicatePhoneNumberException;
import com.nova.anonymousplanet.auth.exception.user.LastAdminWithdrawException;
import com.nova.anonymousplanet.core.util.RegexUtils;
import com.nova.anonymousplanet.auth.exception.user.UserWithdrawnException;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import java.time.Clock;
import java.time.LocalDateTime;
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
    private final RejoinPolicy rejoinPolicy;
    private final Clock clock;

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
     * 이 이메일로 가입할 수 있는지 미리 검사한다. 쓰고 있는 이메일이면 409(AUTH-409-01), 탈퇴한 이메일이면 재가입 정책을 따른다(403).
     * 가입할 때 {@link #register}가 다시 검사하므로, 여기서는 아무것도 바꾸지 않는다.
     */
    @Transactional(readOnly = true)
    public void checkEmailAvailable(String email) {
        userRepository.findByEmailHash(encryptionProvider.hashForSearch(email)).ifPresent(user -> {
            if (isActiveAccount(user)) {
                throw new DuplicateEmailException();
            }
            rejoinPolicy.checkCanRejoin(user);
        });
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

    /**
     * 중복 가입 검사 (CI → 이메일 → 휴대폰).
     * 1. 쓰고 있는 계정과 겹치면 409 (CI·이메일은 AUTH-409-01, 휴대폰은 AUTH-409-02)
     * 2. 탈퇴한 계정과만 겹치면 재가입 정책(RejoinPolicy)을 따른다. 막혀 있으면 403(AUTH-403-01),
     *    허용되면 예전 계정의 이메일·휴대폰·CI를 풀어 주고(releaseIdentity) 바로 DB에 반영해 새 계정과 겹치지 않게 한다.
     */
    private void validateDuplicateUser(UserAuthCommand.RegisterCommand command) {
        // CI가 없으면 건너뛴다. null로 조회하면 CI 없는 다른 계정을 찾아 중복으로 잘못 판단한다.
        String ci = ciOrNull(command);
        Optional<UserEntity> byCi = ci == null ? Optional.empty() : userRepository.findByCiHash(encryptionProvider.hashForSearch(ci));
        Optional<UserEntity> byEmail = userRepository.findByEmailHash(encryptionProvider.hashForSearch(command.email()));
        Optional<UserEntity> byPhone = userRepository.findByPhoneNumberHash(encryptionProvider.hashForSearch(command.phoneNumber()));

        if (byCi.filter(UserAuthService::isActiveAccount).isPresent() || byEmail.filter(UserAuthService::isActiveAccount).isPresent()) {
            throw new DuplicateEmailException();
        }
        if (byPhone.filter(UserAuthService::isActiveAccount).isPresent()) {
            throw new DuplicatePhoneNumberException();
        }

        Set<UserEntity> withdrawn = new LinkedHashSet<>();
        byCi.ifPresent(withdrawn::add);
        byEmail.ifPresent(withdrawn::add);
        byPhone.ifPresent(withdrawn::add);
        if (withdrawn.isEmpty()) {
            return;
        }
        withdrawn.forEach(rejoinPolicy::checkCanRejoin);
        withdrawn.forEach(UserEntity::releaseIdentity);
        userRepository.flush(); // 새 계정 INSERT 보다 먼저 UPDATE 가 나가야 중복 금지 칸에 걸리지 않는다
        log.info("재가입: 탈퇴 계정 {}개의 이메일·휴대폰·CI를 풀어 줌", withdrawn.size());
    }

    /** 탈퇴하지 않은 계정 (정상·대기·정지). 이 계정과 겹치면 중복 가입이다 */
    private static boolean isActiveAccount(UserEntity user) {
        return user.getStatus() != UserStatusCode.WITHDRAWN;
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
        return login(request, deviceId, USER_ROLES);
    }

    /**
     * 관리자 로그인. 일반 로그인과 같고, 관리자 권한(SYSTEM·ADMIN·MANAGER) 계정만 받는다.
     */
    @Transactional
    public UserAuthDto.LoginResponse loginAdmin(UserAuthDto.LoginRequest request, String deviceId) {
        return login(request, deviceId, ADMIN_ROLES);
    }

    /** 일반 로그인이 받는 권한 */
    static final Set<UserRoleCode> USER_ROLES = EnumSet.of(UserRoleCode.USER);
    /** 관리자 로그인이 받는 권한 */
    static final Set<UserRoleCode> ADMIN_ROLES = EnumSet.of(UserRoleCode.SYSTEM, UserRoleCode.ADMIN, UserRoleCode.MANAGER);

    private UserAuthDto.LoginResponse login(UserAuthDto.LoginRequest request, String deviceId, Set<UserRoleCode> allowedRoles) {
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

        // 비밀번호까지 맞은 경우에만 탈퇴했다고 알려 준다 (틀리면 위에서 LOGIN_FAILED 라 가입 여부가 드러나지 않는다)
        if (user.getStatus() == UserStatusCode.WITHDRAWN) {
            throw new UserWithdrawnException();
        }

        if(!user.getStatus().isLoginAllowed()) {
            throw new LoginFailedException()
                    .logContext("reason", "회원 상태가 로그인을 허용하지 않은 상태")
                    .logContext("status", user.getStatus());
        }
        // 일반 앱과 관리자 화면의 로그인을 나눈다. 다른 쪽 계정이어도 같은 LOGIN_FAILED (계정 종류를 알려 주지 않는다)
        if (!allowedRoles.contains(user.getRole())) {
            throw new LoginFailedException()
                    .logContext("reason", "이 로그인에서 받지 않는 권한")
                    .logContext("role", user.getRole());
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
     * 탈퇴: 비밀번호 다시 확인 → 상태만 WITHDRAWN 으로 (데이터는 남긴다) → 모든 기기 로그아웃.
     * 비밀번호가 틀리면 400(AUTH-400-06)이고 로그인 실패 횟수에 들어간다. 비밀번호가 없는 계정(소셜 가입)은 지금은 탈퇴할 수 없다 (소셜 재인증을 붙일 때 바꾼다).
     * 같은 정보로 다시 가입할 수 있는지는 RejoinPolicy(nova.auth.withdrawal.rejoin-after)가 정한다.
     */
    @Transactional
    public void withdraw(Long userId, AccountDto.WithdrawRequest request) {
        UserEntity user = findUser(userId);
        loginAttemptService.checkNotLocked(user.getEmailHash());
        if (user.getPassword() == null || !passwordEncoder.matches(request.password(), user.getPassword())) {
            loginAttemptService.recordFailure(user.getEmailHash());
            throw new CurrentPasswordMismatchException();
        }
        loginAttemptService.recordSuccess(user.getEmailHash());

        // 관리자가 0명이 되면 관리자 화면에 아무도 들어갈 수 없다
        if (user.getRole() == UserRoleCode.ADMIN && userRepository.countByRoleAndStatusNot(UserRoleCode.ADMIN, UserStatusCode.WITHDRAWN) <= 1) {
            throw new LastAdminWithdrawException();
        }

        user.withdraw(LocalDateTime.now(clock));
        tokenService.logoutAll(user.getUuid());
        log.info("회원 탈퇴 userUuid={}, reason={}", user.getUuid(), request.reason());
    }

    /**
     * 첫 관리자 만들기 (서버 시작 때 InitialAdminInitializer 가 부른다).
     * ADMIN 이 이미 있거나, 같은 이메일 계정이 있으면 만들지 않는다. 비밀번호는 가입과 같은 규칙이어야 한다 (아니면 시작 실패).
     * 관리자도 개인정보(암호화한 이메일 등)를 남겨 비밀번호 변경·내 계정 보기가 일반 회원과 똑같이 동작하게 한다.
     *
     * @return 만들었으면 true
     */
    @Transactional
    public boolean createInitialAdminIfAbsent(String email, String password) {
        if (userRepository.existsByRole(UserRoleCode.ADMIN)) {
            log.debug("관리자가 이미 있어 첫 관리자를 만들지 않음");
            return false;
        }
        if (!RegexUtils.isEmailFormat(email) || !RegexUtils.isValidPassword(password)) {
            throw new IllegalStateException("첫 관리자 설정이 잘못되었습니다: 이메일 형식이거나, 비밀번호가 가입 규칙(8~25자, 영문 대소문자·숫자·특수문자)에 맞아야 합니다.");
        }
        String emailHash = encryptionProvider.hashForSearch(email);
        if (userRepository.existsByEmailHash(emailHash)) {
            log.warn("첫 관리자 이메일과 같은 계정이 이미 있어 만들지 않음");
            return false;
        }

        String uuid = UUID.randomUUID().toString();
        String noPhone = "admin:" + uuid; // 관리자는 휴대폰이 없다. 중복 금지 칸이라 계정마다 다른 값을 넣는다
        UserEntity admin = UserEntity.createAdminUser(uuid, emailHash, noPhone, passwordEncoder.encode(password), UserRoleCode.ADMIN);
        admin.registerPrivacy(new UserAuthCommand.UserPrivacyCommand(
                encryptionProvider.encrypt(email), encryptionProvider.encrypt(noPhone), null,
                encryptionProvider.encrypt("관리자"), encryptionProvider.encrypt("-"), encryptionProvider.encrypt("-")));
        userRepository.save(admin);
        log.info("첫 관리자 계정을 만들었습니다 userUuid={}", uuid);
        return true;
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
