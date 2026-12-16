package com.nova.anonymousplanet.gateway.i18n;

import com.nova.anonymousplanet.core.constant.error.CommonErrorCode;
import com.nova.anonymousplanet.core.constant.error.ErrorCode;
import com.nova.anonymousplanet.gateway.constant.GatewayErrorCode;
import com.nova.anonymousplanet.gateway.handler.GatewayExceptionHandler;
import com.nova.anonymousplanet.gateway.util.NovaGatewayResponseUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

/** 게이트웨이가 직접 만드는 오류 응답이 요청 언어로 나가는지 확인 */
class GatewayErrorMessagesTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Locale systemLocale = Locale.getDefault();

    @AfterEach
    void restoreLocale() {
        Locale.setDefault(systemLocale);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "en-US,en;q=0.9 | Your session has expired. Please sign in again.",
            "ja-JP          | 認証セッションの有効期限が切れました。再度ログインしてください。",
            "zh-Hans-CN     | 登录会话已过期，请重新登录。",
            "ko             | 인증 세션이 만료되었습니다. 다시 로그인해주세요.",
            "fr             | 인증 세션이 만료되었습니다. 다시 로그인해주세요."})
    @DisplayName("Accept-Language 의 지원 언어로 메시지를 고르고, 지원하지 않는 언어는 한국어")
    void resolvesByLanguage(String language, String expected) {
        assertThat(GatewayErrorMessages.resolve(exchange(language), GatewayErrorCode.TOKEN_EXPIRED)).isEqualTo(expected);
    }

    @Test
    @DisplayName("언어 헤더가 없으면 서버 OS 언어와 관계없이 한국어")
    void defaultsToKorean() {
        Locale.setDefault(Locale.ENGLISH);

        assertThat(GatewayErrorMessages.resolve(exchange(null), GatewayErrorCode.TOKEN_EXPIRED))
                .isEqualTo(GatewayErrorCode.TOKEN_EXPIRED.getMessage());
    }

    @Test
    @DisplayName("공통 오류(COMMON-*)는 nova-core 의 번역을 쓴다")
    void usesCommonTranslations() {
        assertThat(GatewayErrorMessages.resolve(exchange("en"), CommonErrorCode.TOO_MANY_REQUESTS))
                .isEqualTo("Too many requests. Please try again later.");
    }

    @Test
    @DisplayName("필터·보안이 보내는 오류: 코드와 상태는 그대로, 메시지만 요청 언어")
    void sendErrorIsTranslated() {
        MockServerWebExchange exchange = exchange("en");

        NovaGatewayResponseUtils.sendError(exchange, GatewayErrorCode.TOKEN_EXPIRED).block();

        assertError(exchange, GatewayErrorCode.TOKEN_EXPIRED, "Your session has expired. Please sign in again.");
        assertThat(body(exchange).get("message").asString()).isEqualTo("Your session has expired. Please sign in again.");
    }

    @Test
    @DisplayName("예외 처리기가 보내는 오류도 요청 언어")
    void exceptionHandlerIsTranslated() {
        MockServerWebExchange exchange = exchange("ja");

        new GatewayExceptionHandler(objectMapper)
                .handle(exchange, new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE)).block();

        assertError(exchange, GatewayErrorCode.SERVICE_UNAVAILABLE, "接続先サービスが応答できない状態です。");
    }

    private void assertError(MockServerWebExchange exchange, ErrorCode code, String message) {
        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(code.getStatus());
        JsonNode error = body(exchange).get("error");
        assertThat(error.get("code").asString()).isEqualTo(code.getCode());
        assertThat(error.get("message").asString()).isEqualTo(message);
        assertThat(error.get("displayType").asString()).isEqualTo(code.getDisplayType().name());
    }

    private JsonNode body(MockServerWebExchange exchange) {
        return objectMapper.readTree(exchange.getResponse().getBodyAsString().block());
    }

    private static MockServerWebExchange exchange(String language) {
        MockServerHttpRequest.BaseBuilder<?> request = MockServerHttpRequest.get("/api/auth/v1/users/me");
        if (language != null) {
            request.header("Accept-Language", language);
        }
        return MockServerWebExchange.from(request);
    }
}
