package com.nova.anonymousplanet.persistence.converter;

import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import org.springframework.beans.factory.ObjectProvider;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.persistence.converter
 * fileName : CryptoConverter
 * author : Jinhong Min
 * date : 2026-02-06
 * description : 엔티티 필드를 DB에 암호화해서 저장하는 JPA 컨버터.
 * 사용: {@code @Convert(converter = CryptoConverter.class)}
 *
 * <p>Hibernate가 Spring 빈으로 생성하므로 {@link EncryptionProvider}를 주입받는다.
 * 이 컨버터는 모든 서비스에서 스캔되므로, 암호화 설정이 없는 서비스도 시작될 수 있도록
 * {@link ObjectProvider}로 받고 실제로 쓸 때 꺼낸다.</p>
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-02-06      Jinhong Min      최초 생성
 * 2026-12-09      Claude          코드에 박힌 키 대신 설정 기반 EncryptionProvider 사용
 * ==============================================
 */
@Converter
public class CryptoConverter implements AttributeConverter<String, String> {

    private final ObjectProvider<EncryptionProvider> encryptionProvider;

    public CryptoConverter(ObjectProvider<EncryptionProvider> encryptionProvider) {
        this.encryptionProvider = encryptionProvider;
    }

    @Override
    public String convertToDatabaseColumn(String attribute) {
        return attribute == null ? null : provider().encrypt(attribute);
    }

    @Override
    public String convertToEntityAttribute(String dbData) {
        return dbData == null ? null : provider().decrypt(dbData);
    }

    private EncryptionProvider provider() {
        EncryptionProvider provider = encryptionProvider.getIfAvailable();
        if (provider == null) {
            throw new IllegalStateException("암호화 설정(nova.secret.encryption.key)이 없는 서비스에서 CryptoConverter를 사용했습니다.");
        }
        return provider;
    }
}
