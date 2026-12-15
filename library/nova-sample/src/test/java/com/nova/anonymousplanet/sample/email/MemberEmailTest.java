package com.nova.anonymousplanet.sample.email;

import static org.assertj.core.api.Assertions.assertThat;

import com.nova.anonymousplanet.messaging.schema.email.template.EmailTemplate;
import com.nova.anonymousplanet.messaging.schema.email.template.EventEmail;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MemberEmailTest {

    @Test
    @DisplayName("모든 메일의 파일 위치는 규칙(소문자·숫자·하이픈)에 맞고 이벤트 메일과도 겹치지 않는다")
    void pathsAreValidAndUnique() {
        List<String> paths = Stream.<EmailTemplate>concat(
                Stream.of(MemberEmail.values()), Stream.of(EventEmail.values())).map(EmailTemplate::getPath).toList();

        assertThat(paths).doesNotHaveDuplicates().allMatch(path -> path.matches("[a-z0-9-]+(/[a-z0-9-]+)*"));
    }
}
