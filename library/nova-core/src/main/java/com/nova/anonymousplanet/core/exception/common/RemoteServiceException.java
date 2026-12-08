package com.nova.anonymousplanet.core.exception.common;

import com.nova.anonymousplanet.core.constant.error.RemoteErrorCode;
import com.nova.anonymousplanet.core.exception.NovaApplicationException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.exception.common
 * fileName : RemoteServiceException
 * author : Jinhong Min
 * date : 2026-12-08
 * description :
 * 다른 서비스(Feign) 호출이 Nova 표준 에러 응답으로 실패한 경우
 * - 원격 서비스의 상태/코드/메시지를 그대로 전달한다 (상태가 가변이므로 NovaException을 직접 상속)
 * - 어느 Feign 메서드에서 발생했는지 로그 메시지와 context(feignMethod)에 남긴다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-08      Jinhong Min      최초 생성
 * ==============================================
 */
public class RemoteServiceException extends NovaApplicationException {

    public RemoteServiceException(RemoteErrorCode errorCode, String methodKey) {
        super(errorCode);
        // 로그 템플릿의 {}에 methodKey만 치환 (원격 사용자 메시지는 그대로 전달)
        logContext("feignMethod", methodKey);
        messageArgs(methodKey);
    }
}
