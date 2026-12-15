package com.nova.anonymousplanet.messaging.support;

import java.time.LocalDateTime;

/**
 * 테스트 전용 이벤트 내용. 공통 라이브러리 테스트가 예시 도메인(nova-sample)에 기대지 않게 한다.
 */
public record TestEvent(String id, String email, LocalDateTime createdAt) {
}
