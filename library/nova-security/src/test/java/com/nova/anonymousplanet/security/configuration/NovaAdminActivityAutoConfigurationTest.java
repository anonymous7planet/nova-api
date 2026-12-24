package com.nova.anonymousplanet.security.configuration;

import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.model.activity.ActivityChange;
import com.nova.anonymousplanet.messaging.event.NovaEvent;
import com.nova.anonymousplanet.messaging.producer.outbox.OutboxEventPublisher;
import com.nova.anonymousplanet.messaging.schema.activity.AdminActivityEvent;
import com.nova.anonymousplanet.security.activity.AdminActivityBodyAdvice;
import com.nova.anonymousplanet.security.activity.AdminActivityRecord;
import com.nova.anonymousplanet.security.activity.AdminActivityRecorder;
import com.nova.anonymousplanet.security.activity.OutboxAdminActivityRecorder;
import com.nova.anonymousplanet.security.context.UserInfo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.transaction.PlatformTransactionManager;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.security.configuration
 * fileName : NovaAdminActivityAutoConfigurationTest
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 활동 기록 자동 설정의 조건과 Outbox 로 보내는 내용
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
class NovaAdminActivityAutoConfigurationTest {

    private final OutboxEventPublisher publisher = mock(OutboxEventPublisher.class);
    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(NovaAdminActivityAutoConfiguration.class));

    private WebApplicationContextRunner withOutbox() {
        return runner.withBean(OutboxEventPublisher.class, () -> publisher)
                .withBean(PlatformTransactionManager.class, () -> mock(PlatformTransactionManager.class));
    }

    private static AdminActivityRecord activity(UserInfo user) {
        return new AdminActivityRecord(user, null, null, "CODE_UPDATE", "공통 코드 수정", "REGION_SEOUL", null,
                List.of(new ActivityChange("순서", "1", "2")), "PUT", "/v1/admin/codes/REGION_SEOUL", 200, null, "203.0.113.10");
    }

    private static UserInfo user(UserRoleCode role) {
        return new UserInfo(1L, "uuid", role, UserStatusCode.NORMAL, "10.0.0.1");
    }

    @Test
    @DisplayName("Outbox 를 켜지 않았고 직접 등록한 기록기도 없으면 아무것도 등록하지 않는다")
    void nothingWithoutRecorder() {
        runner.run(context -> assertThat(context).hasNotFailed()
                .doesNotHaveBean(AdminActivityRecorder.class).doesNotHaveBean(AdminActivityBodyAdvice.class).doesNotHaveBean("adminActivityWebMvcConfigurer"));
    }

    @Test
    @DisplayName("Outbox 를 켜면 Outbox 기록기와 인터셉터를 등록한다")
    void outboxRecorder() {
        withOutbox().run(context -> assertThat(context).hasNotFailed()
                .hasSingleBean(OutboxAdminActivityRecorder.class).hasSingleBean(AdminActivityBodyAdvice.class).hasBean("adminActivityWebMvcConfigurer"));
    }

    @Test
    @DisplayName("서비스가 기록기를 직접 등록하면(auth) 그것만 쓴다")
    void customRecorder() {
        withOutbox().withBean("custom", AdminActivityRecorder.class, () -> activity -> { })
                .run(context -> assertThat(context).hasSingleBean(AdminActivityRecorder.class).doesNotHaveBean(OutboxAdminActivityRecorder.class)
                        .hasBean("adminActivityWebMvcConfigurer"));
    }

    @Test
    @DisplayName("관리자의 활동은 Kafka 로 보낼 JSON 으로 바꿨다 되돌려도 그대로다")
    void sendsAdmin() {
        withOutbox().run(context -> {
            context.getBean(AdminActivityRecorder.class).record(activity(user(UserRoleCode.ANALYST)));
            ArgumentCaptor<NovaEvent<?>> sent = ArgumentCaptor.captor();
            verify(publisher).publish(sent.capture());
            assertThat(sent.getValue().topic()).isEqualTo("nova.admin.activity.v1");
            JsonMapper json = JsonMapper.builder().build();
            NovaEvent<AdminActivityEvent> received = json.readValue(json.writeValueAsString(sent.getValue()), new TypeReference<>() { });
            assertThat(received).isEqualTo(sent.getValue());
            assertThat(received.payload().adminUuid()).isEqualTo("uuid");
            assertThat(received.payload().adminRole()).isEqualTo(UserRoleCode.ANALYST);
            assertThat(received.payload().changes()).containsExactly(new ActivityChange("순서", "1", "2"));
        });
    }

    @Test
    @DisplayName("일반 회원과 로그인하지 않은 요청은 보내지 않는다")
    void ignoresMembers() {
        withOutbox().run(context -> {
            context.getBean(AdminActivityRecorder.class).record(activity(user(UserRoleCode.USER)));
            context.getBean(AdminActivityRecorder.class).record(activity(null));
            verifyNoInteractions(publisher);
        });
    }
}
