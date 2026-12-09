package com.nova.anonymousplanet.persistence.converter;

import com.nova.anonymousplanet.persistence.crypto.EncryptionProperties;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * CryptoConverter 단위 테스트
 */
class CryptoConverterTest {

    private static CryptoConverter converter(EncryptionProvider provider) {
        DefaultListableBeanFactory beanFactory = new DefaultListableBeanFactory();
        if (provider != null) {
            beanFactory.registerSingleton("encryptionProvider", provider);
        }
        return new CryptoConverter(beanFactory.getBeanProvider(EncryptionProvider.class));
    }

    @Test
    @DisplayName("DB에는 암호문으로 저장하고, 읽을 때 원문으로 돌려준다")
    void roundTrip() {
        CryptoConverter converter = converter(new EncryptionProvider(
                new EncryptionProperties("test-key-aaaaaaaaaaaaaaaaaaaaaaa", "test-salt", List.of())));

        String column = converter.convertToDatabaseColumn("user@example.com");

        assertThat(column).isNotEqualTo("user@example.com");
        assertThat(converter.convertToEntityAttribute(column)).isEqualTo("user@example.com");
        assertThat(converter.convertToDatabaseColumn(null)).isNull();
        assertThat(converter.convertToEntityAttribute(null)).isNull();
    }

    @Test
    @DisplayName("암호화 설정이 없는 서비스에서도 컨버터는 만들어지고, 실제로 쓸 때만 실패한다")
    void withoutEncryptionConfig() {
        CryptoConverter converter = converter(null);

        assertThat(converter.convertToDatabaseColumn(null)).isNull();
        assertThatThrownBy(() -> converter.convertToDatabaseColumn("value"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("nova.secret.encryption.key");
    }

    @Test
    @DisplayName("복호화에 실패하면 암호문을 그대로 돌려주지 않고 예외를 던진다")
    void decryptFailureThrows() {
        CryptoConverter converter = converter(new EncryptionProvider(
                new EncryptionProperties("test-key-aaaaaaaaaaaaaaaaaaaaaaa", "test-salt", List.of())));

        assertThatThrownBy(() -> converter.convertToEntityAttribute("not-encrypted"))
                .isInstanceOf(IllegalStateException.class);
    }
}
