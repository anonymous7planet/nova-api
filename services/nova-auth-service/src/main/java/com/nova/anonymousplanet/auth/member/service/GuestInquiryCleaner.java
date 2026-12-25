package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.configuration.properties.GuestInquiryProperties;
import com.nova.anonymousplanet.auth.member.repository.GuestInquiryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : GuestInquiryCleaner
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 답변하고 보관 기간이 지난 비회원 문의를 매일 새벽에 지운다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Component
@RequiredArgsConstructor
@EnableConfigurationProperties(GuestInquiryProperties.class)
public class GuestInquiryCleaner {

    private final GuestInquiryRepository guestInquiryRepository;
    private final GuestInquiryProperties properties;
    private final Clock clock;

    @Scheduled(cron = "0 20 5 * * *", zone = "Asia/Seoul")
    public void deleteExpired() {
        if (properties.purgeAfter() == null) {
            return;
        }
        LocalDateTime before = LocalDateTime.now(clock).minus(properties.purgeAfter());
        int deleted = guestInquiryRepository.deleteAnsweredBefore(before);
        if (deleted > 0) {
            log.info("보관 기간이 지난 비회원 문의 삭제 count={}, before={}", deleted, before);
        }
    }
}
