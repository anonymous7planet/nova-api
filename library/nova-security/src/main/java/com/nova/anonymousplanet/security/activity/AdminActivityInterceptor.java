package com.nova.anonymousplanet.security.activity;

import com.nova.anonymousplanet.logging.util.ClientUtils;
import com.nova.anonymousplanet.security.activity.AdminActivityContext.Key;
import com.nova.anonymousplanet.security.context.UserContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

import java.util.Map;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.security.activity
 * fileName : AdminActivityInterceptor
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 API 요청이 끝나면 활동 기록을 남긴다. 권한 검사 인터셉터보다 먼저 등록해야 403 으로 거절된 요청도 남는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@RequiredArgsConstructor
public class AdminActivityInterceptor implements HandlerInterceptor {

    private static final String ADMIN_PATH = "/v1/admin/";

    private final AdminActivityRecorder adminActivityRecorder;

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        if (!(handler instanceof HandlerMethod method)) {
            return;
        }
        AdminActivity activity = method.getMethodAnnotation(AdminActivity.class);
        if (activity == null && !String.valueOf(request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE)).startsWith(ADMIN_PATH)) {
            return;
        }
        String action = activity != null ? activity.code() : method.getMethod().getName();
        String actionName = activity != null ? activity.name() : method.getMethod().getName();
        try {
            adminActivityRecorder.record(new AdminActivityRecord(
                    UserContext.getUserInfo(), value(request, Key.LOGIN_ID), value(request, Key.OWNER_UUID),
                    action, actionName, target(request), value(request, Key.REASON),
                    AdminActivityContext.changes(request.getAttribute(AdminActivityContext.name(Key.CHANGES))),
                    request.getMethod(), request.getRequestURI(), ex != null ? 500 : response.getStatus(), value(request, Key.ERROR_CODE),
                    ClientUtils.getClientIp(request)));
        } catch (RuntimeException e) {
            // 관리자 작업은 이미 끝났으므로 기록에 실패해도 응답은 그대로 둔다
            log.error("관리자 활동 기록 저장 실패 action={}, status={}", action, response.getStatus(), e);
        }
    }

    private static String value(HttpServletRequest request, Key key) {
        return (String) request.getAttribute(AdminActivityContext.name(key));
    }

    /** 주소의 회원 uuid, 관리자 아이디, 공통 코드 ID, 팝업·배너·공지사항·신고·제재·문의 번호. 없으면 본문에서 담아 둔 값 */
    private static String target(HttpServletRequest request) {
        if (request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE) instanceof Map<?, ?> variables) {
            for (String name : new String[]{"userUuid", "loginId", "codeId", "displayId", "noticeId", "reportId", "sanctionId", "inquiryId"}) {
                if (variables.get(name) instanceof String id) {
                    return id;
                }
            }
        }
        return value(request, Key.TARGET);
    }
}
