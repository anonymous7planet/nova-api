package com.nova.anonymousplanet.auth.service;

import java.time.LocalDate;
import org.springframework.data.domain.Page;
import com.nova.anonymousplanet.auth.entity.UserLoginHistoryEntity;
import com.nova.anonymousplanet.auth.entity.UserStatusHistoryEntity;
import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.auth.dto.v1.AccountDto;
import com.nova.anonymousplanet.auth.dto.v1.MemberAccountDto;
import com.nova.anonymousplanet.auth.dto.v1.command.UserAuthCommand;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.entity.UserPrivacyEntity;
import com.nova.anonymousplanet.auth.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.util.MaskingUtils;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : MemberAccountService
 * author : Jinhong Min
 * date : 2026-12-27
 * description : 회원 쪽(auth.member)이 계정을 다루는 하나뿐인 통로. 회원 코드는 계정 엔티티·저장소·표를 직접 쓰지 않는다 (MemberSeparationTest).
 * 회원 서비스를 떼어 내면 이 클래스가 서비스 사이의 호출로 바뀌므로, 엔티티를 돌려주지 않는다.
 * 상태를 바꾸면 AccountEvent 로 프로필의 사본도 맞춘다. 누가 할 수 있는지는 부르는 쪽이 확인한다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-27      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
public class MemberAccountService {

    private final LoginHistoryService loginHistoryService;
    private final UserStatusHistoryService statusHistory;
    private final UserRepository userRepository;
    private final com.nova.anonymousplanet.auth.repository.UserPrivacyRepository userPrivacyRepository;
    private final UserAuthService userAuthService;
    private final TokenService tokenService;
    private final EncryptionProvider encryptionProvider;
    private final ApplicationEventPublisher eventPublisher;
    private final EntityManager entityManager;

    // ---------- 가입과 내 정보 ----------

    /** 계정을 만든다. 프로필은 회원이 로그인한 뒤 저장한다 (lockForProfile) */
    @Transactional
    public MemberAccountDto.Created register(UserAuthCommand.RegisterCommand command) {
        return MemberAccountDto.Created.from(userAuthService.register(command));
    }

    /** 프로필을 만들 계정을 잠그고 읽는다. 관리자 계정은 프로필이 없으므로 404 */
    @Transactional
    public MemberAccountDto.Created lockForProfile(Long userId) {
        UserEntity user = find(userId);
        if (user.getRole() != UserRoleCode.USER) {
            throw new UserNotFoundException();
        }
        return MemberAccountDto.Created.from(user);
    }

    /** 성별 회원 수. 탈퇴한 회원만 빼고 센다 */
    @Transactional(readOnly = true)
    public long countMembers(GenderCode gender) {
        return userRepository.countByRoleAndGenderAndStatusNot(UserRoleCode.USER, gender, UserStatusCode.WITHDRAWN);
    }

    /** 이 시각부터 가입한 회원 수. 가입하고 탈퇴한 사람도 센다 */
    @Transactional(readOnly = true)
    public long countSignupsSince(LocalDateTime since) {
        return userRepository.countByRoleAndCreatedAtGreaterThanEqual(UserRoleCode.USER, since);
    }

    /** 가입 승인 대기로 바꾼다. 가입하는 중에만 부르며 아직 프로필이 없으므로 사본은 맞추지 않는다 */
    @Transactional
    public void waitForApproval(Long userId) {
        UserEntity user = find(userId);
        user.waitForApproval();
        statusHistory.record(user, null, null); // 가입: 이전 상태가 없다
    }

    /** 가입 승인. 사본은 프로필의 승인 값과 함께 부르는 쪽이 바꾼다 (UserProfileEntity.approve) */
    @Transactional
    public void approveRegistration(Long userId) {
        UserEntity user = find(userId);
        UserStatusCode before = user.getStatus();
        user.approveRegistration();
        statusHistory.record(user, before, null);
    }

    @Transactional(readOnly = true)
    public AccountDto.AccountResponse getAccount(Long userId) {
        return userAuthService.getAccount(userId);
    }

    @Transactional
    public void changeAddress(Long userId, String city, String district) {
        userAuthService.changeAddress(userId, city, district);
    }

    // ---------- 상태 ----------

    /** 계정을 잠그고 지금 상태를 읽는다. 같은 회원을 동시에 처리하면 뒤에 온 쪽이 기다린다 */
    @Transactional
    public MemberAccountDto.State lock(Long userId) {
        return MemberAccountDto.State.from(find(userId));
    }

    @Transactional
    public Optional<MemberAccountDto.State> lockByUuid(String userUuid) {
        return userRepository.findByUuidForUpdate(userUuid).map(MemberAccountDto.State::from);
    }

    /** @param until 정지가 끝나는 일시. null 이면 기간이 없다. 로그아웃은 부르는 쪽이 logoutAll 로 한다 */
    @Transactional
    public void suspend(Long userId, String reason, LocalDateTime now, LocalDateTime until) {
        UserEntity user = find(userId);
        UserStatusCode before = user.getStatus();
        user.suspendUntil(reason, now, until);
        statusHistory.record(user, before, reason);
        publishStatus(user);
    }

    @Transactional
    public void resume(Long userId) {
        UserEntity user = find(userId);
        UserStatusCode before = user.getStatus();
        user.resume();
        statusHistory.record(user, before, null);
        publishStatus(user);
    }

    /** 모든 기기에서 바로 로그아웃한다 */
    public void logoutAll(String userUuid) {
        tokenService.logoutAll(userUuid);
    }

    /** 신고 횟수를 1 올린다. 동시에 신고해도 빠지지 않도록 DB 에서 바로 더한다 */
    @Transactional
    public void increaseReportCount(Long userId) {
        userRepository.increaseReportCount(userId);
        eventPublisher.publishEvent(new AccountEvent.Reported(userId));
    }

    // ---------- 관리자 화면 ----------

    /** 관리자 번호 → 로그인 아이디. 아이디가 없는 계정은 들어 있지 않다. null 번호는 무시한다 */
    @Transactional(readOnly = true)
    public Map<Long, String> getLoginIds(Collection<Long> userIds) {
        Set<Long> ids = userIds.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        return ids.isEmpty() ? Map.of() : userRepository.findLoginIds(ids).stream()
                .collect(Collectors.toMap(UserRepository.LoginId::userId, UserRepository.LoginId::loginId));
    }

    /** 관리자의 로그인 아이디. 번호가 null 이거나 아이디가 없으면 null */
    @Transactional(readOnly = true)
    public String getLoginId(Long userId) {
        return userId == null ? null : getLoginIds(List.of(userId)).get(userId);
    }

    /** 회원 번호 → 가린 이름. 개인정보를 지운 회원은 들어 있지 않다 */
    @Transactional(readOnly = true)
    public Map<Long, String> getMaskedNames(Collection<Long> userIds) {
        return userIds.isEmpty() ? Map.of() : userRepository.findAllByIdIn(userIds).stream()
                .filter(user -> user.getPrivacy() != null)
                .collect(Collectors.toMap(UserEntity::getId, this::maskedName));
    }

    /** 상태 이력 (최신 순) */
    @Transactional(readOnly = true)
    public List<UserStatusHistoryEntity> getStatusHistory(Long userId) {
        return statusHistory.find(userId);
    }

    @Transactional(readOnly = true)
    public List<UserEntity> getPastAccounts(Long userId) {
        return userRepository.findPastAccounts(userId);
    }

    /** 회원 번호 → 이름. 개인정보를 지운 회원은 들어 있지 않다 */
    @Transactional(readOnly = true)
    public Map<Long, String> getNames(Collection<Long> userIds) {
        return userRepository.findAllByIdIn(userIds).stream()
                .filter(user -> user.getPrivacy() != null)
                .collect(Collectors.toMap(UserEntity::getId, user -> encryptionProvider.decrypt(user.getPrivacy().getName())));
    }

    @Transactional(readOnly = true)
    public Page<Object[]> getAccessDays(Long userId, int page, int size) {
        return loginHistoryService.findDays(userId, page, size);
    }

    @Transactional(readOnly = true)
    public List<UserLoginHistoryEntity> getAccessLogs(Long userId, LocalDate date) {
        return loginHistoryService.findByDate(userId, date);
    }

    /** 이름이 정확히 같은 회원의 번호. 암호화해 저장하므로 해시로 비교하고, 일부만으로는 찾을 수 없다 */
    @Transactional(readOnly = true)
    public List<Long> findIdsByName(String name) {
        return userPrivacyRepository.findUserIdsByNameHash(encryptionProvider.hashForSearch(name.strip()));
    }

    /** 이메일 또는 휴대폰 번호가 정확히 같은 회원의 번호. 암호화해 저장하므로 해시로 비교하고, 일부만으로는 찾을 수 없다 */
    @Transactional(readOnly = true)
    public List<Long> findMemberIdsByContact(String contact) {
        String value = contact.trim();
        String normalized = value.contains("@") ? value : value.replaceAll("[-\\s]", ""); // 휴대폰은 숫자만 저장한다
        return userRepository.findIdsByContactHash(UserRoleCode.USER, encryptionProvider.hashForSearch(normalized));
    }

    @Transactional(readOnly = true)
    public MemberAccountDto.Detail getDetail(Long userId) {
        UserEntity user = userRepository.findById(userId).orElseThrow(UserNotFoundException::new);
        return new MemberAccountDto.Detail(maskedAccount(user), user.getSuspendedReason(), user.getSuspendedAt(),
                user.getSuspendedUntil(), user.getPurgedAt());
    }

    // ---------- 탈퇴 회원 정리 ----------

    /**
     * 탈퇴한 지 오래된 회원 중 개인정보가 남았거나, 재가입을 막을 이유가 사라진 회원의 번호.
     *
     * @param afterId     이 번호 다음부터 준다
     * @param heldUserIds 제재가 남아 있어 재가입을 계속 막을 회원
     */
    @Transactional(readOnly = true)
    public List<Long> findPurgeTargets(Long afterId, LocalDateTime withdrawnBefore, Collection<Long> heldUserIds, int size) {
        return userRepository.findPurgeTargets(afterId, UserRoleCode.USER, UserStatusCode.WITHDRAWN, withdrawnBefore, heldUserIds, Limit.of(size));
    }

    /** 비밀번호와 이름·연락처·주소를 지운다. 되돌릴 수 없다. 재가입을 막는 해시는 남긴다 (releaseIdentity) */
    @Transactional
    public void purge(Long userId, LocalDateTime now) {
        UserEntity user = find(userId);
        UserPrivacyEntity privacy = user.getPrivacy();
        loginHistoryService.deleteAll(userId); // IP 가 들어 있는 접속 기록도 개인정보다
        user.purge(now); // 연결을 먼저 끊어야 개인정보 줄이 지워진다
        if (privacy != null) {
            entityManager.remove(privacy);
        }
    }

    /** 영구 반려면 재가입을 막고, 이의를 받아들이면 푼다 */
    @Transactional
    public void changeSignupBlock(Long userId, boolean blocked) {
        find(userId).changeSignupBlock(blocked);
    }

    /** 이메일·휴대폰·CI 해시를 지워 같은 정보로 다시 가입할 수 있게 한다 */
    @Transactional
    public void releaseIdentity(Long userId) {
        find(userId).releaseIdentity();
    }

    // ---------- 안에서만 쓰는 것 ----------

    private UserEntity find(Long userId) {
        return userRepository.findForUpdate(userId).orElseThrow(UserNotFoundException::new);
    }

    private void publishStatus(UserEntity user) {
        eventPublisher.publishEvent(new AccountEvent.StatusChanged(user.getId(), user.getStatus(), user.getWithdrawnAt()));
    }

    private String maskedName(UserEntity user) {
        return user.getPrivacy() == null ? null : MaskingUtils.name(encryptionProvider.decrypt(user.getPrivacy().getName()));
    }

    private AccountDto.AccountResponse maskedAccount(UserEntity user) {
        UserPrivacyEntity privacy = user.getPrivacy();
        boolean released = user.isIdentityReleased(); // 탈퇴 후 이메일·휴대폰을 비운 계정
        boolean purged = privacy == null; // 탈퇴하고 기간이 지나 개인정보를 모두 지운 계정
        return new AccountDto.AccountResponse(
                user.getUuid(),
                purged || released ? null : MaskingUtils.email(encryptionProvider.decrypt(privacy.getEmail())),
                maskedName(user),
                purged || released ? null : MaskingUtils.phone(encryptionProvider.decrypt(privacy.getPhoneNumber())),
                purged ? null : encryptionProvider.decrypt(privacy.getCity()),
                purged ? null : encryptionProvider.decrypt(privacy.getDistrict()),
                user.getLoginProvider(),
                new AccountDto.AgreementsResponse(user.getIsTermsAgreed(), user.getIsPrivacyAgreed(),
                        user.getIsLocationAgreed(), user.getIsMarketingAgreed()));
    }
}
