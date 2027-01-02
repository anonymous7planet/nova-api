package com.nova.anonymousplanet.client.account;

import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.core.constant.LoginProviderCode;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.core.dto.InternalPayload;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.client.account
 * fileName : AccountInternalDto
 * author : Jinhong Min
 * date : 2026-12-28
 * description : auth 의 내부 계정 API(/internal/v1/accounts)가 주고받는 값. 부르는 쪽과 auth 가 함께 쓴다.
 * 개인정보가 들어 있는 값은 로그에 남지 않게 toString 을 바꾼다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-28      Jinhong Min      최초 생성
 * ==============================================
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class AccountInternalDto {

    /** 프로필을 만들 때 복사할 계정 값. 시/도와 구/군은 암호문이다 (모든 서비스가 같은 키를 쓴다) */
    public record ProfileSource(Long userId, String userUuid, UserStatusCode status, LocalDateTime createdAt, LocalDateTime lastLoginAt,
                                String city, String cityHash, String district, GenderCode gender, LocalDate birthDate) implements InternalPayload {

        @Override
        public String toString() {
            return "ProfileSource[userId=" + userId + "]";
        }
    }

    /** 지금 상태. 응답을 받은 뒤에 바뀔 수 있으므로, 상태를 바꾸는 API 는 auth 가 다시 확인한다 */
    public record State(Long userId, String userUuid, UserRoleCode role, UserStatusCode status, LocalDateTime suspendedAt,
                        LocalDateTime suspendedUntil, LocalDateTime withdrawnAt, LocalDateTime purgedAt) implements InternalPayload {
    }

    /** 계정 정보. 본인이 볼 때는 원래 값, 관리자가 볼 때(Detail)는 가린 값이다 */
    public record Account(String userUuid, String email, String name, String phoneNumber, String city, String district,
                          LoginProviderCode loginProvider, YesNoCode isTermsAgreed, YesNoCode isPrivacyAgreed,
                          YesNoCode isLocationAgreed, YesNoCode isMarketingAgreed) implements InternalPayload {

        @Override
        public String toString() {
            return "Account[userUuid=" + userUuid + "]";
        }
    }

    /** 관리자 회원 상세 */
    public record Detail(Account account, String suspendedReason, LocalDateTime suspendedAt, LocalDateTime suspendedUntil,
                         LocalDateTime purgedAt) implements InternalPayload {
    }

    /** 회원 번호 → 이름 또는 로그인 아이디. 없는 번호는 들어 있지 않다 */
    public record Names(Map<Long, String> names) implements InternalPayload {
    }

    public record UserIds(List<Long> userIds) implements InternalPayload {
    }

    /** 이름 전체. 주소(URL)에 남지 않게 본문으로 보낸다 */
    public record NameRequest(String name) {

        public NameRequest {
            Objects.requireNonNull(name, "name");
        }

        @Override
        public String toString() {
            return "NameRequest[***]";
        }
    }

    public record AddressRequest(String city, String district) {

        public AddressRequest {
            Objects.requireNonNull(city, "city");
            Objects.requireNonNull(district, "district");
        }

        @Override
        public String toString() {
            return "AddressRequest[***]";
        }
    }

    /** @param contact 이메일 또는 휴대폰 번호 전체. 주소(URL)에 남지 않게 본문으로 보낸다 */
    public record ContactRequest(String contact) {

        public ContactRequest {
            Objects.requireNonNull(contact, "contact");
        }

        @Override
        public String toString() {
            return "ContactRequest[***]";
        }
    }

    /** @param until 정지가 끝나는 일시. null 이면 기간이 없다 */
    public record SuspendRequest(String reason, LocalDateTime startedAt, LocalDateTime until) {

        public SuspendRequest {
            Objects.requireNonNull(reason, "reason");
            Objects.requireNonNull(startedAt, "startedAt");
        }
    }

    /**
     * @param afterId     이 번호 다음부터 준다
     * @param heldUserIds 제재가 남아 있어 재가입을 계속 막을 회원
     */
    public record PurgeTargetRequest(Long afterId, LocalDateTime withdrawnBefore, List<Long> heldUserIds, int size) {

        public PurgeTargetRequest {
            Objects.requireNonNull(afterId, "afterId");
            Objects.requireNonNull(withdrawnBefore, "withdrawnBefore");
            heldUserIds = heldUserIds == null ? List.of() : List.copyOf(heldUserIds);
        }
    }

    /**
     * @param withdrawnBefore 이때보다 먼저 탈퇴한 회원만 지운다. 아니면 409
     * @param releaseIdentity 같은 이메일·휴대폰으로 다시 가입할 수 있게 할지
     */
    public record PurgeRequest(LocalDateTime withdrawnBefore, boolean releaseIdentity) {

        public PurgeRequest {
            Objects.requireNonNull(withdrawnBefore, "withdrawnBefore");
        }
    }

    /** @param reason 반려 사유. 승인이면 null */
    public record ReviewMailRequest(boolean approved, String reason) {
    }

    public record Reviewer(Long userId, String loginId, String name, com.nova.anonymousplanet.core.constant.UserRoleCode role) {
    }

    public record Reviewers(java.util.List<Reviewer> reviewers) implements InternalPayload {
    }

    /** 회원 상태 이력 (최신 순) */
    public record StatusHistory(List<StatusChange> changes) implements InternalPayload {
    }

    /** @param actorLoginId 처리한 관리자 아이디. 본인·자동이면 null */
    public record StatusChange(LocalDateTime changedAt, UserStatusCode from, UserStatusCode to, String reason, String actorLoginId) {
    }

    /** 같은 본인인증으로 만들었던 다른 계정 */
    public record PastAccounts(List<PastAccount> accounts) implements InternalPayload {
    }

    /** @param withdrawnAt 탈퇴 일시. 탈퇴하지 않았으면 null */
    public record PastAccount(Long userId, LocalDateTime joinedAt, LocalDateTime withdrawnAt) {
    }

    /** 접속한 날짜 (최근 날짜부터) */
    public record AccessDays(List<AccessDay> days, long totalDays) implements InternalPayload {
    }

    public record AccessDay(LocalDate date, long count, LocalDateTime lastAt) {
    }

    /** 하루의 접속 기록 (최신 순) */
    public record AccessLogs(List<AccessLog> logs) implements InternalPayload {
    }

    public record AccessLog(LocalDateTime loggedAt, String deviceId, String deviceType, String appVersion, String ipAddress) {
    }
}
