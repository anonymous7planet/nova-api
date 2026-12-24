package com.nova.anonymousplanet.security.activity;

import com.nova.anonymousplanet.core.model.activity.ActivityChange;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.security.activity
 * fileName : AdminActivityContext
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 한 요청 동안 활동 기록에 넣을 값을 모아 두는 곳 (요청 속성에 담는다)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class AdminActivityContext {

    enum Key { LOGIN_ID, OWNER_UUID, TARGET, REASON, ERROR_CODE, CHANGES }

    /** 로그인 정보 없이 부르는 API(로그아웃)에서 확인된 계정. 관리자일 때만 기록된다 */
    public static void owner(String userUuid) {
        put(Key.OWNER_UUID, userUuid);
    }

    /** 로그인 정보 없이 부르는 API(관리자 로그인)에 입력한 아이디 */
    public static void loginId(String loginId) {
        put(Key.LOGIN_ID, loginId);
    }

    /** 주소에 없는 대상 (새로 만드는 것) */
    public static void target(String target) {
        put(Key.TARGET, target);
    }

    /** 바꾸기 전/후 값. 같으면 남기지 않는다. 요청이 실패하면 기록할 때 버린다 */
    public static void change(String field, String before, String after) {
        RequestAttributes request = RequestContextHolder.getRequestAttributes();
        if (request == null || Objects.equals(before, after)) {
            return;
        }
        List<ActivityChange> changes = new ArrayList<>(changes(request.getAttribute(name(Key.CHANGES), RequestAttributes.SCOPE_REQUEST)));
        changes.add(new ActivityChange(field, before, after));
        request.setAttribute(name(Key.CHANGES), changes, RequestAttributes.SCOPE_REQUEST);
    }

    /** 인원 제한의 전/후 값. null 은 제한 없음 */
    public static void limitChange(String field, Integer before, Integer after) {
        change(field, limit(before), limit(after));
    }

    private static String limit(Integer value) {
        return value == null ? "제한 없음" : value.toString();
    }

    @SuppressWarnings("unchecked")
    static List<ActivityChange> changes(Object attribute) {
        return attribute == null ? List.of() : (List<ActivityChange>) attribute;
    }

    static void put(Key key, String value) {
        RequestAttributes request = RequestContextHolder.getRequestAttributes();
        if (request != null && value != null) {
            request.setAttribute(name(key), value, RequestAttributes.SCOPE_REQUEST);
        }
    }

    static String name(Key key) {
        return AdminActivityContext.class.getName() + "." + key;
    }
}
