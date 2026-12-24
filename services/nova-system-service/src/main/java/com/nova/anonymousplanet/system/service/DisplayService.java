package com.nova.anonymousplanet.system.service;

import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.system.constant.DisplayAudienceCode;
import com.nova.anonymousplanet.system.constant.DisplayShapeCode;
import com.nova.anonymousplanet.system.constant.DisplaySiteCode;
import com.nova.anonymousplanet.system.dto.v1.DisplayDto;
import com.nova.anonymousplanet.system.repository.DisplayRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.service
 * fileName : DisplayService
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 화면에 띄울 팝업·배너 조회. 로그인 없이 부르므로 누구나 볼 수 있는 내용만 있다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
public class DisplayService {

    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");
    private static final int MAX_POPUPS = 3;
    private static final int MAX_BANNERS = 2;

    private final DisplayRepository displayRepository;
    private final Clock clock;

    /** 로그인 여부는 화면이 알려 준다 (공개 주소라 게이트웨이가 로그인을 확인하지 않는다) */
    @Transactional(readOnly = true)
    public DisplayDto.DisplaysResponse getActive(DisplaySiteCode site, boolean loggedIn, String lang) {
        LocalDateTime now = koreanNow(clock);
        List<DisplayAudienceCode> audiences = List.of(DisplayAudienceCode.ALL, loggedIn ? DisplayAudienceCode.MEMBER : DisplayAudienceCode.GUEST);
        return new DisplayDto.DisplaysResponse(
                find(site, now, audiences, List.of(DisplayShapeCode.CENTER_POPUP, DisplayShapeCode.BOTTOM_POPUP), MAX_POPUPS, lang),
                find(site, now, audiences, List.of(DisplayShapeCode.TOP_BANNER), MAX_BANNERS, lang));
    }

    private List<DisplayDto.DisplayItem> find(DisplaySiteCode site, LocalDateTime now, List<DisplayAudienceCode> audiences,
                                              List<DisplayShapeCode> shapes, int max, String lang) {
        return displayRepository.findActive(site, YesNoCode.YES, now, audiences, shapes, Limit.of(max)).stream()
                .map(display -> DisplayDto.DisplayItem.of(display, lang))
                .toList();
    }

    /** 기간은 한국 시간으로 저장하므로 지금 시각도 한국 시간으로 비교한다 */
    static LocalDateTime koreanNow(Clock clock) {
        return LocalDateTime.now(clock.withZone(KOREA));
    }
}
