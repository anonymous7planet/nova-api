package com.nova.anonymousplanet.auth.service;

import java.util.Objects;
import org.springframework.context.ApplicationEventPublisher;
import com.nova.anonymousplanet.auth.dto.v1.AccountDto;
import com.nova.anonymousplanet.auth.dto.v1.AdminAccountDto;
import com.nova.anonymousplanet.auth.dto.v1.TokenDto;
import com.nova.anonymousplanet.auth.dto.v1.UserAuthDto;
import com.nova.anonymousplanet.auth.dto.v1.command.UserAuthCommand;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.exception.auth.LoginFailedException;
import com.nova.anonymousplanet.auth.exception.user.DuplicateLoginIdException;
import com.nova.anonymousplanet.core.constant.error.CommonErrorCode;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import com.nova.anonymousplanet.security.activity.AdminActivityContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.security.permission.AdminPermissions;
import java.security.SecureRandom;
import com.nova.anonymousplanet.auth.exception.token.NotFoundTokenException;
import com.nova.anonymousplanet.auth.exception.user.CurrentPasswordMismatchException;
import com.nova.anonymousplanet.auth.exception.user.DuplicateEmailException;
import com.nova.anonymousplanet.auth.exception.user.DuplicatePhoneNumberException;
import com.nova.anonymousplanet.auth.exception.user.UserSuspendedException;
import com.nova.anonymousplanet.auth.exception.user.UserWithdrawnException;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.util.RegexUtils;
import java.time.Clock;
import java.time.LocalDateTime;
import com.nova.anonymousplanet.auth.exception.user.PasswordChangeRequiredException;
import com.nova.anonymousplanet.auth.exception.user.SameAsOldPasswordException;
import com.nova.anonymousplanet.auth.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.core.constant.LoginProviderCode;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import java.util.function.Supplier;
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
 * 2026-12-27      Jinhong Min      생년월일·성별을 계정에 저장
 * ==============================================
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserAuthService {

    private final LoginHistoryService loginHistoryService;
    private final UserStatusHistoryService statusHistory;
    private final UserRepository userRepository;
    private final TokenService tokenService;
    private final LoginAttemptService loginAttemptService;
    private final RejoinPolicy rejoinPolicy;
    private final AdminAccountLimitService adminAccountLimitService;
    private final Clock clock;

    private final PasswordEncoder passwordEncoder;
    private final EncryptionProvider encryptionProvider;

    private final ApplicationEventPublisher eventPublisher;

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

                user.registerIdentity(command.birthDate(), command.gender());
                // 암호화한 개인정보 연결
                user.registerPrivacy(new UserAuthCommand.UserPrivacyCommand(
                        encryptedEmail, encryptedPhoneNumber, encryptedCi, encryptedName, encryptionProvider.hashForSearch(command.name().strip()), encryptedCity, encryptionProvider.hashForSearch(command.city()), encryptedDistrict));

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
        String emailHash = encryptionProvider.hashForSearch(request.email());
        UserEntity user = authenticate(emailHash, () -> userRepository.findByEmailHash(emailHash), request.password(), USER_ROLES);
        loginHistoryService.record(user.getId(), deviceId);
        return issueLogin(user, request.email(), deviceId);
    }

    /**
     * 관리자 로그인. 이메일이 아니라 관리자 아이디(대소문자 구분 없음)로 찾고, 관리자 권한(ADMIN_ROLES) 계정만 받는다.
     * 비밀번호 확인·잠금은 일반 로그인과 같다.
     */
    @Transactional
    public UserAuthDto.AdminLoginResponse loginAdmin(UserAuthDto.AdminLoginRequest request, String deviceId) {
        String loginId = normalizeLoginId(request.loginId());
        UserEntity user = authenticate(adminAttemptKey(loginId), () -> userRepository.findByLoginId(loginId), request.password(), ADMIN_ROLES);
        if (user.isPasswordChangeNeeded()) {
            throw new PasswordChangeRequiredException(); // 비밀번호까지 맞은 경우에만 알려 주고, 토큰은 주지 않는다
        }
        return issueAdminLogin(user, deviceId);
    }

    /**
     * 관리자 비밀번호 변경 후 로그인. 초기 비밀번호로는 로그인할 수 없으므로 토큰 없이 부른다.
     * 비밀번호 확인·잠금은 관리자 로그인과 같다.
     */
    @Transactional
    public UserAuthDto.AdminLoginResponse changeAdminPasswordAndLogin(UserAuthDto.AdminPasswordChangeRequest request, String deviceId) {
        String loginId = normalizeLoginId(request.loginId());
        UserEntity user = authenticate(adminAttemptKey(loginId), () -> userRepository.findByLoginId(loginId), request.currentPassword(), ADMIN_ROLES);
        if (request.newPassword().equals(request.currentPassword())) {
            throw new SameAsOldPasswordException();
        }
        user.changePassword(passwordEncoder.encode(request.newPassword()));
        tokenService.logoutAll(user.getUuid());
        return issueAdminLogin(user, deviceId);
    }

    private UserAuthDto.AdminLoginResponse issueAdminLogin(UserEntity user, String deviceId) {
        TokenDto.IssueResponse token = issueToken(user, deviceId);
        return new UserAuthDto.AdminLoginResponse(user.getLoginId(), decryptName(user), token);
    }

    private static final SecureRandom LOGIN_ID_RANDOM = new SecureRandom();

    /** 일반 로그인이 받는 권한 */
    static final Set<UserRoleCode> USER_ROLES = EnumSet.of(UserRoleCode.USER);
    /** 관리자 로그인이 받는 권한 */
    static final Set<UserRoleCode> ADMIN_ROLES = EnumSet.of(UserRoleCode.SYSTEM, UserRoleCode.ADMIN, UserRoleCode.MANAGER, UserRoleCode.ANALYST);

    /**
     * 계정 찾기 + 비밀번호·상태·권한 확인 (일반·관리자 로그인 공통)
     *
     * @param attemptKey 실패 횟수를 세는 기준 (일반: 이메일 해시, 관리자: 아이디)
     */
    private UserEntity authenticate(String attemptKey, Supplier<Optional<UserEntity>> finder, String password, Set<UserRoleCode> allowedRoles) {
        // 1. 잠긴 계정이면 비밀번호를 비교하지 않는다 (없는 계정도 똑같이 잠긴다)
        loginAttemptService.checkNotLocked(attemptKey);

        // 2. 없는 이메일·비밀번호 없는 계정(소셜)도 가짜 해시와 비교해 응답 시간을 맞춘다 (응답 속도로 가입 여부를 알 수 없게)
        Optional<UserEntity> found = finder.get();
        String encodedPassword = found.map(UserEntity::getPassword).orElse(null);
        boolean matches = passwordEncoder.matches(password, encodedPassword != null ? encodedPassword : dummyPasswordHash());
        if (found.isEmpty() || encodedPassword == null || !matches) {
            boolean locked = loginAttemptService.recordFailure(attemptKey);
            throw new LoginFailedException()
                    .logContext("reason", found.isEmpty() ? "회원 없음" : "패스워드 불일치")
                    .logContext("locked", locked);
        }
        loginAttemptService.recordSuccess(attemptKey);
        UserEntity user = found.get();

        // 비밀번호까지 맞은 경우에만 탈퇴했다고 알려 준다 (틀리면 위에서 LOGIN_FAILED 라 가입 여부가 드러나지 않는다)
        if (user.getStatus() == UserStatusCode.WITHDRAWN) {
            throw new UserWithdrawnException();
        }

        // 정지 기간이 끝났으면 풀고 이어서 로그인한다
        if (user.getSuspendedUntil() != null && user.isSuspensionExpired(LocalDateTime.now(clock))) {
            user.resume();
            statusHistory.record(user, UserStatusCode.SUSPENDED, null);
            eventPublisher.publishEvent(new AccountEvent.StatusChanged(user.getId(), user.getStatus(), null));
        }

        // 정지도 비밀번호가 맞은 회원에게만 알려 준다. 관리자 계정·관리자 로그인은 아래 LOGIN_FAILED
        if (user.getStatus() == UserStatusCode.SUSPENDED && user.getRole() == UserRoleCode.USER && allowedRoles.contains(UserRoleCode.USER)) {
            throw new UserSuspendedException(user.getSuspendedUntil(), user.getSuspendedReason());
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
        return user;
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
        loginHistoryService.record(user.getId(), deviceId);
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
        loginAttemptService.checkNotLocked(attemptKey(user));

        if (user.getPassword() == null || !passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            loginAttemptService.recordFailure(attemptKey(user));
            throw new CurrentPasswordMismatchException();
        }
        loginAttemptService.recordSuccess(attemptKey(user));
        if (passwordEncoder.matches(request.newPassword(), user.getPassword())) {
            throw new SameAsOldPasswordException();
        }

        user.changePassword(passwordEncoder.encode(request.newPassword()));
        // 다른 기기(비밀번호를 알아낸 사람일 수도 있다)는 모두 로그아웃하고, 지금 기기는 새 토큰으로 로그인을 이어 간다
        tokenService.logoutAll(user.getUuid());
        return issueLogin(user, decryptEmail(user), deviceId);
    }

    /**
     * 탈퇴: 비밀번호 다시 확인 → 상태만 WITHDRAWN 으로 (개인정보는 기간이 지나면 WithdrawnMemberCleaner 가 지운다) → 모든 기기 로그아웃.
     * 비밀번호가 틀리면 400(AUTH-400-06)이고 로그인 실패 횟수에 들어간다. 비밀번호가 없는 계정(소셜 가입)은 지금은 탈퇴할 수 없다 (소셜 재인증을 붙일 때 바꾼다).
     * 같은 정보로 다시 가입할 수 있는지는 RejoinPolicy(nova.auth.withdrawal.rejoin-after)가 정한다.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED) // 최고관리자 수를 셀 때 방금 끝난 다른 변경까지 보이게 한다
    public void withdraw(Long userId, AccountDto.WithdrawRequest request) {
        UserEntity user = findUser(userId);
        loginAttemptService.checkNotLocked(attemptKey(user));
        if (user.getPassword() == null || !passwordEncoder.matches(request.password(), user.getPassword())) {
            loginAttemptService.recordFailure(attemptKey(user));
            throw new CurrentPasswordMismatchException();
        }
        loginAttemptService.recordSuccess(attemptKey(user));

        if (user.getRole() == UserRoleCode.SYSTEM) {
            adminAccountLimitService.checkNotLastSuperAdmin();
        }

        AdminActivityContext.change("상태", user.getStatus().getDesc(), UserStatusCode.WITHDRAWN.getDesc());
        UserStatusCode before = user.getStatus();
        user.withdraw(LocalDateTime.now(clock));
        if (user.getRole() == UserRoleCode.USER) {
            statusHistory.record(user, before, null); // 탈퇴 사유는 회원이 쓴 글이라 남기지 않는다
        }
        eventPublisher.publishEvent(new AccountEvent.StatusChanged(user.getId(), user.getStatus(), user.getWithdrawnAt()));
        tokenService.logoutAll(user.getUuid());
        log.info("회원 탈퇴 userUuid={}, reason={}", user.getUuid(), request.reason());
    }

    /**
     * 첫 관리자 준비 (서버 시작 때 InitialAdminInitializer 가 부른다).
     * - 최고관리자(SYSTEM)가 한 명도 없으면 만든다. 비밀번호는 가입과 같은 규칙이어야 한다 (아니면 시작 실패).
     * - 아이디 없이 만든 예전 관리자가 한 명뿐이면 그 계정에 아이디를 붙인다. 비밀번호는 바꾸지 않는다.
     * 관리자도 개인정보 줄을 남겨 비밀번호 변경·내 계정 보기가 일반 회원과 똑같이 동작하게 한다.
     */
    @Transactional
    public void prepareInitialAdmin(String configuredLoginId, String password) {
        if (!RegexUtils.isAdminId(configuredLoginId)) {
            throw new IllegalStateException("첫 관리자 설정이 잘못되었습니다: 아이디는 영문으로 시작하고 영문·숫자 4~20자여야 합니다.");
        }
        String loginId = normalizeLoginId(configuredLoginId);
        if (userRepository.existsByRole(UserRoleCode.SYSTEM)) {
            assignLoginIdToOnlyAdmin(loginId);
            return;
        }
        if (password == null || password.isBlank()) {
            log.warn("첫 관리자 비밀번호(NOVA_ADMIN_PASSWORD)가 없어 만들지 않음");
            return;
        }
        if (!RegexUtils.isValidPassword(password)) {
            throw new IllegalStateException("첫 관리자 설정이 잘못되었습니다: 비밀번호가 가입 규칙(8~25자, 영문 대소문자·숫자·특수문자)에 맞아야 합니다.");
        }
        if (userRepository.existsByLoginId(loginId)) {
            log.warn("첫 관리자와 같은 아이디의 계정이 이미 있어 만들지 않음");
            return;
        }

        UserEntity admin = newAdmin(loginId, "관리자", password, UserRoleCode.SYSTEM);
        userRepository.save(admin);
        log.info("첫 관리자 계정을 만들었습니다 userUuid={}", admin.getUuid());
    }

    private UserEntity newAdmin(String loginId, String name, String password, UserRoleCode role) {
        String uuid = UUID.randomUUID().toString();
        String noContact = UserEntity.noContact(uuid);
        UserEntity admin = UserEntity.createAdminUser(uuid, loginId, passwordEncoder.encode(password), role);
        admin.registerPrivacy(new UserAuthCommand.UserPrivacyCommand(
                encryptionProvider.encrypt(noContact), encryptionProvider.encrypt(noContact), null,
                encryptionProvider.encrypt(name), encryptionProvider.hashForSearch(name.strip()), encryptionProvider.encrypt("-"), encryptionProvider.hashForSearch("-"), encryptionProvider.encrypt("-")));
        return admin;
    }

    /**
     * 관리자 계정 추가. 최고관리자(SYSTEM)만 할 수 있고 다른 권한은 403 이다.
     * 초기 비밀번호는 서버가 만들어 응답으로 한 번만 돌려준다 (인코딩해서 저장하므로 다시 볼 수 없다. 로그에도 남기지 않는다).
     *
     * READ_COMMITTED: 인원을 셀 때 방금 끝난 다른 추가까지 보이게 한다 (AdminAccountLimitService 참고).
     *
     * @param creator 추가하는 관리자 (게이트웨이가 인증한 사용자 정보)
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AdminAccountDto.CreateResponse createAdmin(UserInfo creator, AdminAccountDto.CreateRequest request) {
        AdminPermissions.requireSuperAdmin(creator);
        adminAccountLimitService.checkSeat(request.role());
        String loginId = request.loginId() != null ? normalizeLoginId(request.loginId()) : generateLoginId();
        if (userRepository.existsByLoginId(loginId)) {
            throw new DuplicateLoginIdException();
        }

        String initialPassword = InitialPasswordGenerator.generate();
        String name = request.name().trim();
        UserEntity admin = newAdmin(loginId, name, initialPassword, request.role());
        admin.assignInitialPassword(admin.getPassword()); // 본인이 바꾸기 전에는 로그인할 수 없다
        try {
            userRepository.saveAndFlush(admin);
        } catch (DataIntegrityViolationException e) {
            throw new DuplicateLoginIdException(); // 같은 아이디를 동시에 추가함
        }
        AdminActivityContext.change("권한", null, request.role().getCode());
        log.info("관리자 계정 추가 userUuid={}, role={}, creatorUuid={}", admin.getUuid(), request.role(), creator.userUuid());
        return new AdminAccountDto.CreateResponse(admin.getUuid(), loginId, name, request.role(), initialPassword);
    }

    /**
     * 관리자 비밀번호 초기화. 최고관리자(SYSTEM)만 다른 관리자에게 할 수 있다 (본인은 비밀번호 변경을 쓴다).
     * 새 초기 비밀번호를 한 번만 돌려주고, 모든 기기를 로그아웃하고 로그인 잠금을 푼다.
     */
    @Transactional
    public AdminAccountDto.PasswordResetResponse resetAdminPassword(UserInfo operator, String requestedLoginId) {
        AdminPermissions.requireSuperAdmin(operator);
        String loginId = normalizeLoginId(requestedLoginId);
        UserEntity target = userRepository.findByLoginId(loginId)
                .filter(UserAuthService::isActiveAccount)
                .orElseThrow(UserNotFoundException::new);
        if (target.getUuid().equals(operator.userUuid())) {
            throw new ForbiddenException(CommonErrorCode.AUTH_FORBIDDEN);
        }

        String initialPassword = InitialPasswordGenerator.generate();
        target.assignInitialPassword(passwordEncoder.encode(initialPassword));
        tokenService.logoutAll(target.getUuid());
        loginAttemptService.unlock(attemptKey(target));
        log.info("관리자 비밀번호 초기화 userUuid={}, operatorUuid={}", target.getUuid(), operator.userUuid());
        return new AdminAccountDto.PasswordResetResponse(loginId, initialPassword);
    }

    /** 겹치지 않는 아이디 (admin + 숫자 8자리) */
    private String generateLoginId() {
        String loginId;
        do {
            loginId = "admin" + (10_000_000 + LOGIN_ID_RANDOM.nextInt(90_000_000));
        } while (userRepository.existsByLoginId(loginId));
        return loginId;
    }

    /** 아이디가 있는 관리자가 하나라도 있으면 할 일이 없고, 아이디 없는 관리자가 여러 명이면 누구 것인지 알 수 없어 붙이지 않는다 */
    private void assignLoginIdToOnlyAdmin(String loginId) {
        List<UserEntity> admins = userRepository.findAllByRoleAndStatusNot(UserRoleCode.SYSTEM, UserStatusCode.WITHDRAWN);
        if (admins.isEmpty() || admins.stream().anyMatch(admin -> admin.getLoginId() != null)) {
            return;
        }
        if (admins.size() > 1) {
            log.warn("아이디 없는 관리자가 {}명이라 자동으로 붙이지 않음. tb_user.login_id 를 직접 넣어야 로그인할 수 있다", admins.size());
            return;
        }
        if (userRepository.existsByLoginId(loginId)) {
            log.warn("같은 아이디의 계정이 이미 있어 관리자에게 아이디를 붙이지 않음");
            return;
        }
        admins.getFirst().assignLoginId(loginId);
        log.info("기존 관리자에게 로그인 아이디를 붙였습니다 userUuid={}", admins.getFirst().getUuid());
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
        var address = new AccountEvent.AddressChanged(userId, encryptionProvider.encrypt(city), encryptionProvider.hashForSearch(city), encryptionProvider.encrypt(district));
        findUser(userId).getPrivacy().changeAddress(address.city(), address.cityHash(), address.district());
        eventPublisher.publishEvent(address);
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
                decryptEmail(user),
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
        TokenDto.IssueResponse token = issueToken(user, deviceId);
        String name = decryptName(user);

        return new UserAuthDto.LoginResponse(email, name, user.getGender(), token);
    }

    private TokenDto.IssueResponse issueToken(UserEntity user, String deviceId) {
        TokenDto.IssueResponse token = tokenService.Issue(new TokenDto.IssueRequest(user.getId(), user.getUuid(), deviceId, user.getRole(), user.getStatus()));
        // 토큰 발급까지 성공한 로그인만 기록한다. (변경 감지로 트랜잭션 종료 시 UPDATE)
        LocalDateTime before = user.getLastLoginAt();
        user.updateLastLogin();
        if (!Objects.equals(before, user.getLastLoginAt())) { // 1시간 안에 다시 로그인하면 바뀌지 않는다
            eventPublisher.publishEvent(new AccountEvent.LoggedIn(user.getId(), user.getLastLoginAt()));
        }
        return token;
    }

    /** 이름은 암호화되어 저장되어 있어 복호화한다. 개인정보가 없으면 null */
    private String decryptName(UserEntity user) {
        return user.getPrivacy() != null ? encryptionProvider.decrypt(user.getPrivacy().getName()) : null;
    }

    /** 이메일이 없는 관리자(아이디 로그인)는 저장용 대체 값 대신 null */
    private String decryptEmail(UserEntity user) {
        String email = encryptionProvider.decrypt(user.getPrivacy().getEmail());
        return UserEntity.noContact(user.getUuid()).equals(email) ? null : email;
    }

    /** 로그인 실패 횟수를 세는 기준. 로그인할 때와 같아야 비밀번호 변경·탈퇴의 실패도 함께 센다 */
    private static String attemptKey(UserEntity user) {
        return user.getLoginId() != null ? adminAttemptKey(user.getLoginId()) : user.getEmailHash();
    }

    private static String adminAttemptKey(String loginId) {
        return "admin:" + loginId;
    }

    static String normalizeLoginId(String loginId) {
        return loginId.toLowerCase(Locale.ROOT);
    }
}
