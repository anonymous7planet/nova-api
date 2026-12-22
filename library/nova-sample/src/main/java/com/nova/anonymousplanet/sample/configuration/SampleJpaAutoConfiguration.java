package com.nova.anonymousplanet.sample.configuration;

import com.nova.anonymousplanet.sample.converter.SampleConverters;
import jakarta.persistence.EntityManager;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurationPackage;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.sample.configuration
 * fileName : SampleJpaAutoConfiguration
 * author : Jinhong Min
 * date : 2026-12-15
 * description :
 * 예시 코드 Enum 변환기({@code @Converter(autoApply = true)})를 JPA가 찾도록 패키지를 등록한다.
 * 이 등록이 없으면 DB에 코드 값이 아닌 다른 값이 저장될 수 있다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-15      Jinhong Min      최초 생성
 * ==============================================
 */
@AutoConfiguration
@ConditionalOnClass(EntityManager.class)
@AutoConfigurationPackage(basePackageClasses = SampleConverters.class)
public class SampleJpaAutoConfiguration {
}
