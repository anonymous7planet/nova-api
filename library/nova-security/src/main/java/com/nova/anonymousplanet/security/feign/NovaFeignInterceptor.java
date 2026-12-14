package com.nova.anonymousplanet.security.feign;

import com.nova.anonymousplanet.core.constant.LogContextCode;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import feign.RequestInterceptor;
import feign.RequestTemplate;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.context.i18n.LocaleContextHolder;

import java.util.List;
import java.util.Locale;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.security.feign
 * fileName : NovaFeignInterceptor
 * author : Jinhong Min
 * date : 2026-02-02
 * description :
 * 서비스 간 직접 호출(Feign) 시 요청 문맥을 다음 서비스로 전파
 * - 보안: 게이트웨이 시크릿, 호출한 서비스 이름
 * - 사용자: ID, UUID, 권한, 상태 (받는 쪽 NovaSecurityFilter가 UserContext로 복원)
 * - 추적: trace id, 클라이언트 IP, 기기 종류 (받는 쪽 로그가 같은 trace id로 이어짐)
 * - 언어: 현재 요청의 Locale (받는 쪽 오류 메시지가 같은 언어로 나감)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-02-02      Jinhong Min      최초 생성
 * 2026-12-10      Jinhong Min      회원 상태·trace id·클라이언트 IP·언어가 전달되지 않던 문제 수정
 * 2026-12-14      Jinhong Min      기기 ID(X-Device-Id) 전달 추가
 * ==============================================
 */
@RequiredArgsConstructor
public class NovaFeignInterceptor implements RequestInterceptor {

    /**
     * MDC에서 꺼내 그대로 넘기는 추적 정보
     * - SPAN_ID는 서비스(구간)마다 새로 만들기 때문에 넘기지 않는다.
     */
    private static final List<LogContextCode> PROPAGATED_MDC_CODES = List.of(
            LogContextCode.TRACE_ID,
            LogContextCode.CLIENT_IP,
            LogContextCode.DEVICE_ID,
            LogContextCode.DEVICE_TYPE
    );

    /** 서비스 밖(외부 시스템) 호환용. 받는 서비스는 X-Client-IP 를 읽는다 */
    private static final String FORWARDED_FOR_HEADER = "X-Forwarded-For";

    private final String gatewaySecret;
    private final String clientName; // spring.application.name


    @Override
    public void apply(RequestTemplate template) {
        template.header(LogContextCode.GATEWAY_SECRET.getHeaderKey(), gatewaySecret);
        template.header(LogContextCode.SERVICE_NAME.getHeaderKey(), clientName);

        UserInfo userInfo = UserContext.getUserInfo();
        if (userInfo != null) {
            template.header(LogContextCode.USER_ID.getHeaderKey(), String.valueOf(userInfo.userId()));
            if (userInfo.userUuid() != null) {
                template.header(LogContextCode.USER_UUID.getHeaderKey(), userInfo.userUuid());
            }
            if (userInfo.userRole() != null) {
                template.header(LogContextCode.USER_ROLE.getHeaderKey(), userInfo.userRole().getCode());
            }
            if (userInfo.userStatus() != null) {
                template.header(LogContextCode.USER_STATUS.getHeaderKey(), userInfo.userStatus().getCode());
            }
        }

        propagateMdc(template);
        propagateLocale(template);
    }

    private void propagateMdc(RequestTemplate template) {
        for (LogContextCode code : PROPAGATED_MDC_CODES) {
            String value = MDC.get(code.getMdcKey());
            if (value == null || value.isBlank()) {
                continue;
            }
            template.header(code.getHeaderKey(), value);
            if (code == LogContextCode.CLIENT_IP) {
                template.header(FORWARDED_FOR_HEADER, value);
            }
        }
    }

    /**
     * 요청 처리 중이면 LocaleContextHolder에 현재 요청의 Locale(게이트웨이가 정한 언어)이 들어 있다.
     */
    private void propagateLocale(RequestTemplate template) {
        Locale locale = LocaleContextHolder.getLocale();
        String languageTag = locale.toLanguageTag();
        template.header(LogContextCode.ACCEPT_LANGUAGE.getHeaderKey(), languageTag);
    }
}
