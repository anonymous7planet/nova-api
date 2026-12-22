package com.nova.anonymousplanet.notification.template;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.notification.template
 * fileName : RenderedEmail
 * author : Jinhong Min
 * date : 2026-12-15
 * description : 값을 채운 메일 (제목은 템플릿의 {@code <title>})
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-15      Jinhong Min      최초 생성
 * ==============================================
 */
public record RenderedEmail(String subject, String html) {
}
