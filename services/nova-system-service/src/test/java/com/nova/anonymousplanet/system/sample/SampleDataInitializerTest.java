package com.nova.anonymousplanet.system.sample;

import com.nova.anonymousplanet.system.constant.DisplaySiteCode;
import com.nova.anonymousplanet.system.constant.DisplayStatusCode;
import com.nova.anonymousplanet.system.constant.NoticeStatusCode;
import com.nova.anonymousplanet.system.entity.DisplayEntity;
import com.nova.anonymousplanet.system.entity.FaqEntity;
import com.nova.anonymousplanet.system.entity.NoticeEntity;
import com.nova.anonymousplanet.system.repository.DisplayRepository;
import com.nova.anonymousplanet.system.repository.FaqRepository;
import com.nova.anonymousplanet.system.repository.NoticeRepository;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.mock.env.MockEnvironment;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.sample
 * fileName : SampleDataInitializerTest
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 샘플 공지사항·팝업·배너·FAQ 가 화면의 모든 상태를 채우고, 입력 규칙에 맞으며, 개발자 PC 에서만 만들어지는지 확인
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
class SampleDataInitializerTest {

    /** 서버 시계는 UTC 01:00, 한국은 10:00 */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-24T01:00:00Z"), ZoneOffset.UTC);
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 24, 10, 0);

    private final NoticeRepository notices = mock(NoticeRepository.class);
    private final DisplayRepository displays = mock(DisplayRepository.class);
    private final FaqRepository faqs = mock(FaqRepository.class);

    @Configuration
    @Import(SampleDataInitializer.class)
    static class Config {
    }

    private SampleDataInitializer initializer(String... profiles) {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles(profiles);
        return new SampleDataInitializer(notices, displays, faqs, CLOCK, environment);
    }

    @Test
    @DisplayName("비어 있으면 앱과 광고 사이트 것을 만들고, 화면에서 볼 모든 상태가 들어 있다")
    @SuppressWarnings("unchecked")
    void creates() {
        initializer("local").run(null);

        ArgumentCaptor<List<NoticeEntity>> savedNotices = ArgumentCaptor.forClass(List.class);
        ArgumentCaptor<List<DisplayEntity>> savedDisplays = ArgumentCaptor.forClass(List.class);
        ArgumentCaptor<List<FaqEntity>> savedFaqs = ArgumentCaptor.forClass(List.class);
        verify(notices).saveAll(savedNotices.capture());
        verify(displays).saveAll(savedDisplays.capture());
        verify(faqs).saveAll(savedFaqs.capture());

        assertThat(savedNotices.getValue()).extracting(notice -> notice.statusAt(NOW)).contains(NoticeStatusCode.values());
        assertThat(savedNotices.getValue()).extracting(NoticeEntity::getSite).contains(DisplaySiteCode.values());
        assertThat(savedNotices.getValue()).filteredOn(notice -> !notice.isVisible()).extracting(NoticeEntity::getTitle).containsExactly("숨긴 공지 예시");
        assertThat(savedDisplays.getValue()).extracting(display -> display.statusAt(NOW)).contains(DisplayStatusCode.values());
        assertThat(savedDisplays.getValue()).extracting(DisplayEntity::getSite).contains(DisplaySiteCode.values());
        assertThat(savedDisplays.getValue()).filteredOn(display -> !display.isVisible()).extracting(DisplayEntity::getTitle).containsExactly("꺼 둔 팝업 예시");
        assertThat(savedFaqs.getValue()).extracting(FaqEntity::getSite).contains(DisplaySiteCode.values());
        assertThat(savedFaqs.getValue()).filteredOn(faq -> !faq.isVisible()).extracting(FaqEntity::getQuestion).containsExactly("숨긴 질문 예시");
    }

    @Test
    @DisplayName("이미 하나라도 있는 표에는 만들지 않는다")
    void skipsExisting() {
        when(notices.count()).thenReturn(1L);
        when(faqs.count()).thenReturn(1L);

        initializer("docker").run(null);

        verify(notices, never()).saveAll(any());
        verify(faqs, never()).saveAll(any());
        verify(displays).saveAll(any());
    }

    @Test
    @DisplayName("모든 내용이 관리자 화면의 입력 규칙(글자 수, 주소 모양)에 맞는다")
    void followsRules() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = factory.getValidator();
            Stream.of(SampleContents.notices(NOW), SampleContents.displays(NOW), SampleContents.faqs()).flatMap(List::stream)
                    .forEach(request -> assertThat(validator.validate(request)).as(request.toString()).isEmpty());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "dev", "staging", "prod", "local,prod"})
    @DisplayName("서버 프로필이 하나라도 있거나 프로필이 없으면 시작하지 않는다")
    void failsOnServer(String profiles) {
        String[] active = profiles.isEmpty() ? new String[0] : profiles.split(",");
        assertThatThrownBy(() -> initializer(active)).isInstanceOf(IllegalStateException.class).hasMessageContaining("local, docker 프로필에서만");
    }

    @Test
    @DisplayName("켜지 않으면 등록되지 않는다")
    void offByDefault() {
        new ApplicationContextRunner().withUserConfiguration(Config.class)
                .run(context -> assertThat(context).hasNotFailed().doesNotHaveBean(SampleDataInitializer.class));
    }
}
