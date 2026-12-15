package com.nova.anonymousplanet.notification.template;

/**
 * 값을 채운 메일 (제목은 템플릿의 {@code <title>})
 */
public record RenderedEmail(String subject, String html) {
}
