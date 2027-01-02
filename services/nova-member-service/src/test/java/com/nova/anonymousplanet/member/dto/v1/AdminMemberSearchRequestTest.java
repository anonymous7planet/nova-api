package com.nova.anonymousplanet.member.dto.v1;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.dto.v1
 * fileName : AdminMemberSearchRequestTest
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 회원 목록 조건의 나이 계산 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
class AdminMemberSearchRequestTest {

    @Test
    @DisplayName("만 24~30세: 오늘 24번째 생일인 회원부터 내일 31번째 생일인 회원까지")
    void age() {
        AdminMemberDto.SearchQuery query = new AdminMemberDto.SearchRequest(null, null, null, null, null, null, null, null, 24, 30, null, null, null, null, null, null, null, null, null, null)
                .toQuery(LocalDate.of(2026, 12, 25), null);

        assertThat(query.bornUntil()).as("이날까지 태어난 회원").isEqualTo(LocalDate.of(2002, 12, 25));
        assertThat(query.bornAfter()).as("이날 뒤에 태어난 회원").isEqualTo(LocalDate.of(1995, 12, 25));
    }

    @Test
    @DisplayName("조건을 보내지 않으면 조건이 하나도 없고 최근 가입 순이다")
    void empty() {
        AdminMemberDto.SearchRequest request = new AdminMemberDto.SearchRequest(null, null, null, null, null, null, null, null, null, null, " ", null, null, null, null, null, null, null, null, null);

        assertThat(request.toQuery(LocalDate.of(2026, 12, 25), null)).isEqualTo(AdminMemberDto.SearchQuery.builder().build());
        assertThat(request.city()).as("빈칸은 조건이 아니다").isNull();
        assertThat(request.sort().getSort().getOrderFor("id").isDescending()).isTrue();
    }
}
