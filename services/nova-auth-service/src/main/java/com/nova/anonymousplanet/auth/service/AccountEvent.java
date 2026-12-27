package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.core.constant.UserStatusCode;

import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : AccountEvent
 * author : Jinhong Min
 * date : 2026-12-27
 * description : 회원 계정이 바뀌었다고 같은 서버 안에 알린다. 회원 쪽이 받아 자기 표의 사본을 맞춘다.
 * 계정을 바꾸는 트랜잭션 안에서 올린다. 받는 쪽도 같은 트랜잭션이라 둘 다 저장되거나 둘 다 취소된다.
 * 회원의 상태·마지막 로그인·사는 곳을 바꾸는 코드를 새로 만들면 반드시 올린다. 관리자 계정은 올려도 아무 일이 없다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-27      Jinhong Min      최초 생성
 * ==============================================
 */
public sealed interface AccountEvent {

    Long userId();

    /** 정지·해제·탈퇴. withdrawnAt 은 탈퇴한 계정만 있다 */
    record StatusChanged(Long userId, UserStatusCode status, LocalDateTime withdrawnAt) implements AccountEvent {
    }

    /** 신고를 받아 신고 횟수가 1 늘었다 */
    record Reported(Long userId) implements AccountEvent {
    }

    record LoggedIn(Long userId, LocalDateTime lastLoginAt) implements AccountEvent {
    }

    /** 사는 곳을 바꿨다. 시/도와 구/군은 암호문이다 */
    record AddressChanged(Long userId, String city, String cityHash, String district) implements AccountEvent {

        @Override
        public String toString() { // 로그에 주소 값이 남지 않게 한다
            return "AddressChanged[userId=" + userId + "]";
        }
    }

    /** 비어 있던 시/도 해시를 채웠다. city 는 해시를 만든 암호문으로, 그 사이에 바뀌지 않았는지 볼 때 쓴다 */
    record CityHashFilled(Long userId, String city, String cityHash) implements AccountEvent {

        @Override
        public String toString() {
            return "CityHashFilled[userId=" + userId + "]";
        }
    }
}
