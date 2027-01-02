package com.nova.anonymousplanet.member.entity;

import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import com.nova.anonymousplanet.member.constant.FriendRequestStatusCode;
import com.nova.anonymousplanet.member.constant.MemberModeCode;
import com.nova.anonymousplanet.persistence.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.entity
 * fileName : FriendRequestEntity
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 친구 요청. 수락하면 이 행이 친구 관계가 된다. 기록은 매칭 학습에 쓰므로 지우지 않는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Entity
@Table(name = "tb_friend_request",
        uniqueConstraints = @UniqueConstraint(name = "uk_friend_request_users", columnNames = {"requester_user_id", "receiver_user_id", "mode_code"}),
        indexes = {
                @Index(name = "idx_friend_request_receiver", columnList = "receiver_user_id, status_code"),
                @Index(name = "idx_friend_request_requested_at", columnList = "requested_at"),
                @Index(name = "idx_friend_request_accepted_at", columnList = "accepted_at")
        })
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FriendRequestEntity extends BaseEntity {

    /** 답을 기다리는 기간 */
    public static final int VALID_DAYS = 7;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "friend_request_id")
    private Long id;

    @Column(name = "mode_code", nullable = false, updatable = false, length = 20, comment = "모드 (FRIEND 친구찾기, DATING 소개팅/맞선)")
    private MemberModeCode mode;

    @Column(name = "requester_user_id", nullable = false, updatable = false, comment = "요청을 보낸 회원 ID")
    private Long requesterUserId;

    @Column(name = "receiver_user_id", nullable = false, updatable = false, comment = "요청을 받은 회원 ID")
    private Long receiverUserId;

    @Column(name = "status_code", nullable = false, length = 20, comment = "상태 (PENDING, ACCEPTED, REJECTED, CANCELLED, ENDED)")
    private FriendRequestStatusCode status;

    @Column(name = "requested_at", nullable = false, comment = "요청 일시")
    private LocalDateTime requestedAt;

    @Column(name = "accepted_at", comment = "수락 일시 (친구가 된 일시)")
    private LocalDateTime acceptedAt;

    @Column(name = "rejected_at", comment = "거절 일시")
    private LocalDateTime rejectedAt;

    @Column(name = "cancelled_at", comment = "보낸 쪽이 취소한 일시. 이미 거절된 요청을 취소하면 상태는 REJECTED 로 두고 이 값만 남긴다")
    private LocalDateTime cancelledAt;

    @Column(name = "ended_at", comment = "친구를 삭제했거나 차단·신고로 끝난 일시. 다시 요청해도 남긴다")
    private LocalDateTime endedAt;

    public static FriendRequestEntity create(MemberModeCode mode, Long requesterUserId, Long receiverUserId, LocalDateTime now) {
        FriendRequestEntity request = new FriendRequestEntity();
        request.mode = mode;
        request.requesterUserId = requesterUserId;
        request.receiverUserId = receiverUserId;
        request.status = FriendRequestStatusCode.PENDING;
        request.requestedAt = now;
        return request;
    }

    /** 친구를 삭제한 뒤 다시 요청한다. 두 회원 사이에 한 방향의 기록은 하나뿐이라 새로 만들지 않고 다시 쓴다 */
    public void requestAgain(LocalDateTime now) {
        status = FriendRequestStatusCode.PENDING;
        requestedAt = now;
        acceptedAt = null;
        rejectedAt = null;
        cancelledAt = null;
    }

    /** 받은 쪽이 답할 수 있는지 */
    public boolean isAnswerable(LocalDateTime now) {
        return status == FriendRequestStatusCode.PENDING && !isExpired(now);
    }

    /** 보낸 쪽이 아직 답을 기다리고 있는지. 거절된 것을 모르므로 거절도 포함한다 */
    public boolean isAwaited(LocalDateTime now) {
        return statusForRequester(now) == FriendRequestStatusCode.PENDING && cancelledAt == null;
    }

    /** 보낸 쪽에 보여 줄 상태 (PENDING, ACCEPTED, ENDED). 거절당한 것이 드러나지 않게 기간이 끝날 때까지 대기 중으로 보여 준다 */
    public FriendRequestStatusCode statusForRequester(LocalDateTime now) {
        if (status == FriendRequestStatusCode.ACCEPTED) {
            return status;
        }
        return acceptedAt != null || isExpired(now) ? FriendRequestStatusCode.ENDED : FriendRequestStatusCode.PENDING;
    }

    public LocalDateTime getExpiresAt() {
        return requestedAt.plusDays(VALID_DAYS);
    }

    private boolean isExpired(LocalDateTime now) {
        return !now.isBefore(getExpiresAt());
    }

    public void accept(LocalDateTime now) {
        status = FriendRequestStatusCode.ACCEPTED;
        acceptedAt = now;
    }

    public void reject(LocalDateTime now) {
        status = FriendRequestStatusCode.REJECTED;
        rejectedAt = now;
    }

    public void cancel(LocalDateTime now) {
        if (status == FriendRequestStatusCode.PENDING) {
            status = FriendRequestStatusCode.CANCELLED;
        }
        cancelledAt = now;
    }

    @Column(name = "service_mode_code", length = 10, comment = "요청할 때의 서비스 (DATE, MATCH). 친구찾기는 비어 있음")
    private ServiceModeCode serviceMode;

    /** 요청할 때의 서비스를 남긴다. 매칭 통계를 나눌 때 쓴다 */
    public FriendRequestEntity inService(ServiceModeCode serviceMode) {
        this.serviceMode = serviceMode;
        return this;
    }
}
