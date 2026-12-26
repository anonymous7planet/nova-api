package com.nova.anonymousplanet.auth.member.socket;

import com.nova.anonymousplanet.core.constant.LogContextCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.security.context.UserContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.util.StringUtils;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Map;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.socket
 * fileName : ChatSocketHandshakeInterceptor
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 채팅 신호를 연결할 때 회원을 확인한다. 토큰은 게이트웨이가 이미 확인했고, 기기 ID 도 게이트웨이가 토큰에서 꺼낸 값이다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
public class ChatSocketHandshakeInterceptor implements HandshakeInterceptor {

    static final String USER_ID = "userId";
    static final String USER_UUID = "userUuid";
    static final String DEVICE_ID = "deviceId";

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler handler, Map<String, Object> attributes) {
        UserInfo user = UserContext.getUserInfo();
        String deviceId = request.getHeaders().getFirst(LogContextCode.DEVICE_ID.getHeaderKey());
        if (user == null || !StringUtils.hasText(user.userUuid()) || !StringUtils.hasText(deviceId)) {
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }
        if (!user.isUser() || user.userStatus() == UserStatusCode.PENDING) { // 채팅 API 와 같다: 승인받기 전에는 채팅할 수 없다
            response.setStatusCode(HttpStatus.FORBIDDEN);
            return false;
        }
        attributes.put(USER_ID, user.userId());
        attributes.put(USER_UUID, user.userUuid());
        attributes.put(DEVICE_ID, deviceId);
        return true;
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler handler, Exception exception) {
        // 할 일이 없다
    }
}
