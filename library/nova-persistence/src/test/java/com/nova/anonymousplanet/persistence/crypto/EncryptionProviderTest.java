package com.nova.anonymousplanet.persistence.crypto;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * EncryptionProvider 단위 테스트 (테스트 전용 키 사용)
 */
class EncryptionProviderTest {

    private static final String KEY_A = "test-key-aaaaaaaaaaaaaaaaaaaaaaa";   // 32바이트
    private static final String KEY_B = "test-key-bbbbbbbbbbbbbbbbbbbbbbb";   // 32바이트
    private static final String SALT = "test-salt";

    private static EncryptionProvider provider(String key, String... previousKeys) {
        return new EncryptionProvider(new EncryptionProperties(key, SALT, List.of(previousKeys)));
    }

    @Test
    @DisplayName("암호화한 값을 다시 복호화하면 원문이 나온다 (한글 포함)")
    void roundTrip() {
        EncryptionProvider provider = provider(KEY_A);

        String encrypted = provider.encrypt("홍길동 user@example.com");

        assertThat(encrypted).isNotEqualTo("홍길동 user@example.com");
        assertThat(provider.decrypt(encrypted)).isEqualTo("홍길동 user@example.com");
    }

    @Test
    @DisplayName("같은 평문도 매번 다른 암호문이 나온다 (IV가 매번 새로 만들어짐)")
    void randomIv() {
        EncryptionProvider provider = provider(KEY_A);

        assertThat(provider.encrypt("same")).isNotEqualTo(provider.encrypt("same"));
    }

    @Test
    @DisplayName("null은 암호화·복호화·해시 모두 null을 돌려준다")
    void nullSafe() {
        EncryptionProvider provider = provider(KEY_A);

        assertThat(provider.encrypt(null)).isNull();
        assertThat(provider.decrypt(null)).isNull();
        assertThat(provider.hashForSearch(null)).isNull();
    }

    @Test
    @DisplayName("키 교체: 예전 키로 암호화된 데이터는 previous-keys로 복호화되고, 새로 암호화할 때는 현재 키를 쓴다")
    void keyRotation() {
        String oldData = provider(KEY_A).encrypt("old-data");
        EncryptionProvider rotated = provider(KEY_B, KEY_A);

        assertThat(rotated.decrypt(oldData)).isEqualTo("old-data");

        String newData = rotated.encrypt("new-data");
        assertThat(provider(KEY_B).decrypt(newData)).isEqualTo("new-data");
        assertThatThrownBy(() -> provider(KEY_A).decrypt(newData)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("다른 키로 암호화된 값은 복호화하지 못하고, 예외 메시지에 데이터가 들어가지 않는다")
    void wrongKey() {
        String encrypted = provider(KEY_A).encrypt("secret-value");

        assertThatThrownBy(() -> provider(KEY_B).decrypt(encrypted))
                .isInstanceOf(IllegalStateException.class)
                .message().doesNotContain("secret-value").doesNotContain(encrypted);
    }

    @Test
    @DisplayName("Base64가 아니거나 너무 짧은 값은 IllegalStateException")
    void invalidCipherText() {
        EncryptionProvider provider = provider(KEY_A);

        assertThatThrownBy(() -> provider.decrypt("not base64 !!")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> provider.decrypt(Base64.getEncoder().encodeToString(new byte[5])))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("기존 저장 형식(Base64(IV + 암호문))과 호환된다")
    void compatibleFormat() {
        String encrypted = provider(KEY_A).encrypt("abc");
        byte[] decoded = Base64.getDecoder().decode(encrypted);

        // IV 12바이트 + 평문 3바이트 + GCM 태그 16바이트
        assertThat(decoded).hasSize(12 + 3 + 16);
    }

    @Test
    @DisplayName("검색용 해시는 항상 같고, 기존 방식 SHA-256(salt + 평문)과 같은 값이다")
    void hashForSearch() throws Exception {
        EncryptionProvider provider = provider(KEY_A);

        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        digest.update(SALT.getBytes(StandardCharsets.UTF_8));
        String expected = HexFormat.of().formatHex(digest.digest("user@example.com".getBytes(StandardCharsets.UTF_8)));

        assertThat(provider.hashForSearch("user@example.com"))
                .isEqualTo(expected)
                .isEqualTo(provider(KEY_B).hashForSearch("user@example.com")) // 키를 바꿔도 해시는 그대로
                .hasSize(64);
    }

    @Test
    @DisplayName("키가 32바이트가 아니거나 salt가 없으면 시작할 때 실패하고, 메시지에 키 값이 들어가지 않는다")
    void invalidProperties() {
        assertThatThrownBy(() -> provider("short-key"))
                .isInstanceOf(IllegalArgumentException.class)
                .message().contains("nova.secret.encryption.key").doesNotContain("short-key");
        assertThatThrownBy(() -> provider(null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> provider(KEY_A, "bad-previous"))
                .isInstanceOf(IllegalArgumentException.class)
                .message().contains("previous-keys[0]").doesNotContain("bad-previous");
        assertThatThrownBy(() -> new EncryptionProvider(new EncryptionProperties(KEY_A, " ", null)))
                .isInstanceOf(IllegalStateException.class)
                .message().contains("nova.secret.encryption.salt");
        assertThatThrownBy(() -> new EncryptionProvider(new EncryptionProperties(KEY_A, "${NOVA_ENCRYPTION_SALT}", null)))
                .isInstanceOf(IllegalStateException.class)
                .message().contains("nova.secret.encryption.salt");
    }
}
