package com.nova.anonymousplanet.web.i18n;

import com.nova.anonymousplanet.core.constant.error.ErrorCode;
import com.nova.anonymousplanet.core.constant.error.RemoteErrorCode;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.web.i18n
 * fileName : ErrorMessageResolver
 * author : Jinhong Min
 * date : 2026-12-11
 * description :
 * 오류 응답의 사용자 메시지를 요청 언어에 맞게 고른다.
 * - 메시지 파일(i18n/messages_<언어>.properties)에서 {@code error.<코드>} 키를 찾는다.
 * - 없으면 ErrorCode의 한국어 기본 메시지를 쓴다. (파일을 채우지 않아도 동작은 기존과 같다)
 * - 원격 서비스 오류(RemoteErrorCode)는 원격 서비스가 이미 요청 언어로 만든 메시지를 그대로 쓴다.
 * - 메시지의 {} 자리에는 ErrorCode와 같은 순서로 값을 넣는다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-11      Jinhong Min      최초 생성
 * ==============================================
 */
public class ErrorMessageResolver {

    private final MessageSource messageSource; // 없으면(null) 항상 기본 메시지

    public ErrorMessageResolver(MessageSource messageSource) {
        this.messageSource = messageSource;
    }

    /**
     * ErrorCode의 사용자 메시지를 현재 요청 언어로 찾아 {} 자리에 args를 넣는다.
     */
    public String resolve(ErrorCode errorCode, Object... args) {
        if (errorCode instanceof RemoteErrorCode) {
            return errorCode.getMessage();
        }
        return ErrorCode.format(lookup(errorCode.getMessageKey(), errorCode.getMessage()), args);
    }

    /**
     * 키에 해당하는 문구를 현재 요청 언어로 찾는다. 없으면 defaultText.
     */
    public String text(String key, String defaultText) {
        return lookup(key, defaultText);
    }

    private String lookup(String key, String defaultText) {
        if (messageSource == null) {
            return defaultText;
        }
        // 인자를 넘기지 않아 MessageFormat 처리를 하지 않는다: {} 와 작은따옴표가 문구 그대로 유지된다
        return messageSource.getMessage(key, null, defaultText, LocaleContextHolder.getLocale());
    }
}
