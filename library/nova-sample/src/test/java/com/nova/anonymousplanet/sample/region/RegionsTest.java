package com.nova.anonymousplanet.sample.region;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("시·도, 구·군 목록")
class RegionsTest {

    @Test
    @DisplayName("시·도 16곳과 구·군 227곳 + 세종·제주의 시. 겹치는 이름이 없다")
    void counts() {
        assertThat(Regions.all()).hasSize(16);
        assertThat(Regions.all().values().stream().mapToInt(java.util.List::size).sum()).isEqualTo(230);
        Regions.all().values().forEach(districts -> assertThat(districts).doesNotHaveDuplicates());
    }

    @Test
    @DisplayName("직접 입력한 값은 하나로 정해질 때만 목록 값으로 바꾼다")
    void normalize() {
        assertThat(Regions.normalize("서울특별시", "마포")).contains(new Regions.Region("서울", "마포구"));
        assertThat(Regions.normalize("광주", "북구")).contains(new Regions.Region("전남광주", "북구"));
        assertThat(Regions.normalize("인천", "서구")).isEmpty();
        assertThat(Regions.normalize("경기", "분당")).isEmpty();
        assertThat(Regions.normalize("달나라", "마포구")).isEmpty();
        assertThat(Regions.contains("서울", "마포")).isFalse();
    }
}
