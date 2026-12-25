package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.configuration.properties.ReportEvidenceProperties;
import com.nova.anonymousplanet.auth.member.constant.ReportReasonCode;
import com.nova.anonymousplanet.auth.member.entity.UserReportEntity;
import com.nova.anonymousplanet.auth.member.repository.ReportEvidenceRepository;
import com.nova.anonymousplanet.auth.member.repository.UserReportRepository;
import com.nova.anonymousplanet.auth.storage.FileStorage;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.Period;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : ReportEvidencePurgeServiceTest
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 신고 증거 삭제 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
class ReportEvidencePurgeServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2028, 12, 25, 5, 10);
    private static final Clock CLOCK = Clock.fixed(NOW.toInstant(ZoneOffset.UTC), ZoneOffset.UTC);

    private final ReportEvidenceRepository evidence = mock(ReportEvidenceRepository.class);
    private final UserReportRepository reports = mock(UserReportRepository.class);
    private final FileStorage storage = mock(FileStorage.class);
    private final EntityManager entityManager = mock(EntityManager.class);
    private final UserReportEntity report = UserReportEntity.create(1L, 2L, ReportReasonCode.ABUSE, "욕설");

    private ReportEvidencePurgeService service(Period purgeAfter) {
        when(reports.findForHandling(7L)).thenReturn(Optional.of(report));
        return new ReportEvidencePurgeService(evidence, reports, storage, entityManager, new ReportEvidenceProperties(purgeAfter), CLOCK);
    }

    private void expired(boolean expired) {
        LocalDateTime twoYearsAgo = LocalDateTime.of(2026, 12, 25, 5, 10);
        when(evidence.isExpired(eq(7L), eq(twoYearsAgo), eq(twoYearsAgo), any(), any(), any())).thenReturn(expired);
        when(evidence.findFileKeys(7L)).thenReturn(List.of("reports/7/a.png"));
        when(evidence.findUnsharedImageKeys(7L)).thenReturn(List.of("chats/5/b.jpg"));
    }

    @Test
    @DisplayName("내용·파일·대화를 지우고 회원 번호는 남긴다. 파일은 DB 가 성공한 뒤에 지운다")
    void purge() {
        expired(true);
        service(Period.ofYears(2)).purge(7L);

        assertThat(report.getDescription()).isNull();
        assertThat(report.getEvidencePurgedAt()).isEqualTo(NOW);
        assertThat(report.getReporterUserId()).isEqualTo(1L);
        assertThat(report.getReportedUserId()).isEqualTo(2L);
        InOrder order = inOrder(evidence, entityManager, storage);
        order.verify(evidence).findUnsharedImageKeys(7L);
        order.verify(evidence).deleteMessages(7L);
        order.verify(entityManager).flush();
        order.verify(storage).delete("reports/7/a.png");
        order.verify(storage).delete("chats/5/b.jpg");
    }

    @Test
    @DisplayName("찾은 뒤에 새 제재가 생겨 지울 수 없게 됐으면 아무것도 지우지 않는다")
    void notExpiredAnymore() {
        expired(false);
        assertThatThrownBy(() -> service(Period.ofYears(2)).purge(7L)).isInstanceOf(IllegalStateException.class);
        assertThat(report.getDescription()).isEqualTo("욕설");
        verify(evidence, never()).deleteFiles(any());
        verifyNoInteractions(storage);
    }

    @Test
    @DisplayName("기간을 정하지 않으면 찾지도 지우지도 않는다")
    void disabled() {
        ReportEvidencePurgeService service = service(null);
        assertThat(service.findTargets(0L, 100)).isEmpty();
        assertThatThrownBy(() -> service.purge(7L)).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(evidence, storage);
    }

    @ParameterizedTest
    @ValueSource(strings = {"P29D", "P0D", "P-2Y"})
    @DisplayName("30일보다 짧은 기간은 시작할 수 없다")
    void tooShort(String period) {
        assertThatThrownBy(() -> new ReportEvidenceProperties(Period.parse(period))).isInstanceOf(IllegalArgumentException.class);
        assertThat(new ReportEvidenceProperties(Period.ofDays(30)).purgeAfter()).isEqualTo(Period.ofDays(30));
    }

    @Test
    @DisplayName("한 건이 실패해도 나머지는 지우고, 끝까지 이어서 찾는다")
    void cleaner() {
        ReportEvidencePurgeService service = mock(ReportEvidencePurgeService.class);
        when(service.findTargets(0L, ReportEvidenceCleaner.BATCH)).thenReturn(List.of(3L, 5L));
        when(service.findTargets(5L, ReportEvidenceCleaner.BATCH)).thenReturn(List.of(8L));
        when(service.findTargets(8L, ReportEvidenceCleaner.BATCH)).thenReturn(List.of());
        doThrow(new IllegalStateException("실패")).when(service).purge(3L);

        new ReportEvidenceCleaner(service).purgeExpired();

        verify(service).purge(5L);
        verify(service).purge(8L);
    }
}
