package com.nova.anonymousplanet.auth.dto.v1;

import java.time.LocalDate;
import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.dto.v1
 * fileName : MemberAccountDto
 * author : Jinhong Min
 * date : 2026-12-27
 * description : MemberAccountService 가 회원 쪽에 돌려주는 계정 정보. 계정 엔티티는 밖으로 내보내지 않는다. API 응답으로 쓰지 않는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-27      Jinhong Min      최초 생성
 * ==============================================
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class MemberAccountDto {

    /** 프로필을 만들 계정. 프로필에 사본을 만들 때 쓴다. 시/도와 구/군은 암호문이다 */
    public record Created(Long userId, String userUuid, UserStatusCode status, LocalDateTime createdAt, LocalDateTime lastLoginAt,
                          String city, String cityHash, String district, GenderCode gender, LocalDate birthDate) {

        public static Created from(UserEntity user) {
            return new Created(user.getId(), user.getUuid(), user.getStatus(), user.getCreatedAt(), user.getLastLoginAt(),
                    user.getPrivacy().getCity(), user.getPrivacy().getCityHash(), user.getPrivacy().getDistrict(),
                    user.getGender(), user.getBirthDate());
        }

        @Override
        public String toString() { // 로그에 주소 값이 남지 않게 한다
            return "Created[userId=" + userId + "]";
        }
    }

    /** 잠근 때의 상태. 그 뒤에 바꾼 값은 들어 있지 않다 */
    public record State(Long userId, String userUuid, UserRoleCode role, UserStatusCode status, LocalDateTime suspendedAt,
                        LocalDateTime suspendedUntil, LocalDateTime withdrawnAt, LocalDateTime purgedAt) {

        public static State from(UserEntity user) {
            return new State(user.getId(), user.getUuid(), user.getRole(), user.getStatus(), user.getSuspendedAt(),
                    user.getSuspendedUntil(), user.getWithdrawnAt(), user.getPurgedAt());
        }
    }

    /** 관리자 회원 상세. account 의 이름·이메일·휴대폰은 가린 값이다 */
    public record Detail(AccountDto.AccountResponse account, String suspendedReason, LocalDateTime suspendedAt,
                         LocalDateTime suspendedUntil, LocalDateTime purgedAt) {
    }
}
