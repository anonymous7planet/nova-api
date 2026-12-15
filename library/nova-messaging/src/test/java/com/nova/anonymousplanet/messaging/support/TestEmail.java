package com.nova.anonymousplanet.messaging.support;

import com.nova.anonymousplanet.messaging.schema.email.template.EmailTemplate;
import java.util.List;
import lombok.Getter;

/**
 * 테스트 전용 메일
 */
@Getter
public enum TestEmail implements EmailTemplate {

    CODE("test/code", "필요한 값이 있는 메일", "code"),

    ;

    private final String path;
    private final String description;
    private final List<String> requiredVariables;

    TestEmail(String path, String description, String... requiredVariables) {
        this.path = path;
        this.description = description;
        this.requiredVariables = List.of(requiredVariables);
    }
}
