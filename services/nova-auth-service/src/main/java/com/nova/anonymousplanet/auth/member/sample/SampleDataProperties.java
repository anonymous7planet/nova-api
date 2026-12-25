package com.nova.anonymousplanet.auth.member.sample;

import com.nova.anonymousplanet.core.util.RegexUtils;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.sample
 * fileName : SampleDataProperties
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 화면 확인용 샘플 데이터 설정. 개발자 PC(local, docker)에서만 켤 수 있다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
@ConfigurationProperties(prefix = "nova.sample-data")
public record SampleDataProperties(
        /* true 면 서버가 켜질 때 샘플 데이터를 한 번 만든다 (환경 변수 NOVA_SAMPLEDATA_ENABLED) */
        boolean enabled,
        /* 샘플 회원·관리자의 로그인 비밀번호 (환경 변수 NOVA_SAMPLEDATA_PASSWORD). 저장소에 적지 않고 로그에 남기지 않는다 */
        String password
) {
    public SampleDataProperties {
        if (enabled && (password == null || !RegexUtils.isValidPassword(password))) {
            throw new IllegalArgumentException("샘플 데이터를 켜려면 NOVA_SAMPLEDATA_PASSWORD 에 가입 규칙(8~25자, 영문 대소문자·숫자·특수문자)에 맞는 비밀번호를 넣어야 합니다.");
        }
    }

    /** 비밀번호가 로그에 남지 않게 한다 */
    @Override
    public String toString() {
        return "SampleDataProperties[enabled=" + enabled + ", password=" + (password == null ? "null" : "****") + "]";
    }
}
