package com.nova.anonymousplanet.persistence.crypto;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.persistence.crypto
 * fileName : EncryptionProperties
 * author : Jinhong Min
 * date : 2026-12-09
 * description : 개인정보 암호화 설정 (nova-api-config의 nova.secret.encryption.*)
 *
 * <pre>
 * nova:
 *   secret:
 *     encryption:
 *       key: 현재 암호화 키 (UTF-8 기준 정확히 32바이트, AES-256)
 *       salt: 검색용 해시 salt
 *       previous-keys:        # 키 교체 중에만 사용. 예전 키로 암호화된 데이터를 읽기 위함
 *         - 이전 키
 * </pre>
 *
 * @param key          현재 키. 새로 암호화하는 값은 항상 이 키를 사용한다.
 * @param salt         검색용 해시 salt. 바꾸면 기존 해시로 검색할 수 없게 되므로 교체하지 않는다.
 * @param previousKeys 이전 키 목록. 복호화할 때만 사용한다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-09      Jinhong Min      최초 생성
 * ==============================================
 */
@ConfigurationProperties(prefix = "nova.secret.encryption")
public record EncryptionProperties(
        String key,
        String salt,
        List<String> previousKeys
) {
    public EncryptionProperties {
        previousKeys = previousKeys == null ? List.of() : List.copyOf(previousKeys);
    }
}
