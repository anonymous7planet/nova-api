package com.nova.anonymousplanet.sample.configuration;

import static org.assertj.core.api.Assertions.assertThat;

import com.nova.anonymousplanet.core.constant.BaseEnum;
import com.nova.anonymousplanet.sample.constant.MbtiCode;
import com.nova.anonymousplanet.sample.converter.SampleConverters;
import jakarta.persistence.AttributeConverter;
import java.lang.reflect.ParameterizedType;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurationPackages;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.annotation.ImportCandidates;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.orm.jpa.persistenceunit.PersistenceManagedTypesScanner;

/**
 * 예시 코드 Enum이 DB에 코드 값으로 저장되도록 변환기가 JPA에 등록되는지 확인
 */
class SampleJpaAutoConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(SampleJpaAutoConfiguration.class));

    @Test
    @DisplayName("예시 변환기가 모두 JPA 스캔 대상에 들어간다")
    void registersConverters() {
        runner.run(context -> {
            String[] packages = AutoConfigurationPackages.get(context.getBeanFactory()).toArray(String[]::new);

            assertThat(new PersistenceManagedTypesScanner(new DefaultResourceLoader()).scan(packages).getManagedClassNames())
                    .containsAll(converters().stream().map(Class::getName).toList());
        });
    }

    @Test
    @DisplayName("예시 코드 Enum마다 변환기가 있고, 코드 값으로 바꿨다가 그대로 되돌린다")
    @SuppressWarnings("unchecked")
    void convertsEveryCode() throws Exception {
        assertThat(converters()).hasSize(12);
        assertThat(converters()).extracting(SampleJpaAutoConfigurationTest::enumOf).doesNotHaveDuplicates()
                .allMatch(type -> type.getPackage().equals(MbtiCode.class.getPackage()));

        for (Class<?> type : converters()) {
            var constructor = type.getDeclaredConstructor();
            constructor.setAccessible(true);
            var converter = (AttributeConverter<Object, Object>) constructor.newInstance();
            for (Object value : enumOf(type).getEnumConstants()) {
                Object code = converter.convertToDatabaseColumn(value);
                assertThat(code).isEqualTo(((BaseEnum<?>) value).getCode());
                assertThat(converter.convertToEntityAttribute(code)).isEqualTo(value);
            }
        }
    }

    @Test
    @DisplayName("imports 파일에 등록되어 있다")
    void registeredInImportsFile() {
        assertThat(ImportCandidates.load(AutoConfiguration.class, getClass().getClassLoader()))
                .contains(SampleJpaAutoConfiguration.class.getName());
    }

    private static List<Class<?>> converters() {
        return Arrays.asList(SampleConverters.class.getDeclaredClasses());
    }

    private static Class<?> enumOf(Class<?> converter) {
        return (Class<?>) ((ParameterizedType) converter.getGenericSuperclass()).getActualTypeArguments()[0];
    }
}
