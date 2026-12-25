package com.nova.anonymousplanet.system.sample;

import com.nova.anonymousplanet.system.entity.DisplayEntity;
import com.nova.anonymousplanet.system.entity.FaqEntity;
import com.nova.anonymousplanet.system.entity.NoticeEntity;
import com.nova.anonymousplanet.system.repository.DisplayRepository;
import com.nova.anonymousplanet.system.repository.FaqRepository;
import com.nova.anonymousplanet.system.repository.NoticeRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.IntStream;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.sample
 * fileName : SampleDataInitializer
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 화면 확인용 공지사항·팝업·배너·FAQ 를 서버가 켜질 때 만든다. 개발자 PC(local, docker)에서만 켤 수 있다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Component
@ConditionalOnBooleanProperty("nova.sample-data.enabled") // 환경 변수 NOVA_SAMPLEDATA_ENABLED
public class SampleDataInitializer implements ApplicationRunner {

    private final NoticeRepository noticeRepository;
    private final DisplayRepository displayRepository;
    private final FaqRepository faqRepository;
    private final Clock clock;

    public SampleDataInitializer(NoticeRepository noticeRepository, DisplayRepository displayRepository, FaqRepository faqRepository,
                                 Clock clock, Environment environment) {
        if (!environment.acceptsProfiles(Profiles.of("(local | docker) & !dev & !staging & !prod"))) {
            throw new IllegalStateException("샘플 데이터는 local, docker 프로필에서만 켤 수 있습니다: NOVA_SAMPLEDATA_ENABLED 를 지우세요.");
        }
        this.noticeRepository = noticeRepository;
        this.displayRepository = displayRepository;
        this.faqRepository = faqRepository;
        this.clock = clock;
    }

    /** 표마다 비어 있을 때만 만든다. 직접 등록한 것이 있으면 섞지 않는다 */
    @Override
    public void run(ApplicationArguments args) {
        // 게시 일시와 기간은 한국 시간으로 저장한다
        LocalDateTime now = LocalDateTime.now(clock.withZone(ZoneId.of("Asia/Seoul"))).truncatedTo(ChronoUnit.SECONDS);
        if (noticeRepository.count() == 0) {
            List<NoticeEntity> notices = SampleContents.notices(now).stream().map(NoticeEntity::create).toList();
            IntStream.range(0, notices.size()).forEach(i -> notices.get(i).changeVisibility(i != SampleContents.HIDDEN_NOTICE));
            noticeRepository.saveAll(notices);
            log.info("샘플 공지사항 {}개를 만들었습니다", notices.size());
        }
        if (displayRepository.count() == 0) {
            List<DisplayEntity> displays = SampleContents.displays(now).stream().map(DisplayEntity::create).toList();
            IntStream.range(0, displays.size()).forEach(i -> displays.get(i).changeVisibility(i != SampleContents.HIDDEN_DISPLAY));
            displayRepository.saveAll(displays);
            log.info("샘플 팝업·배너 {}개를 만들었습니다", displays.size());
        }
        if (faqRepository.count() == 0) {
            List<FaqEntity> faqs = SampleContents.faqs().stream().map(FaqEntity::create).toList();
            IntStream.range(0, faqs.size()).forEach(i -> faqs.get(i).changeVisibility(i != SampleContents.HIDDEN_FAQ));
            faqRepository.saveAll(faqs);
            log.info("샘플 FAQ {}개를 만들었습니다", faqs.size());
        }
    }
}
