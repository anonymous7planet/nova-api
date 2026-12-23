package com.nova.anonymousplanet.persistence.crypto;

import com.nova.anonymousplanet.core.util.SecretUtils;

import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.persistence.crypto
 * fileName : EncryptionProvider
 * author : Jinhong Min
 * date : 2026-01-06
 * description : 개인정보 양방향 암호화(AES-256-GCM)와 검색용 단방향 해시(SHA-256)
 *
 * <ul>
 *   <li>키는 {@link EncryptionProperties}(설정 저장소)로 받는다. 코드에 키를 두지 않는다.</li>
 *   <li>저장 형식: Base64(IV 12바이트 + 암호문 + 인증 태그). 기존 데이터와 같은 형식이다.</li>
 *   <li>키 교체: 새 키를 {@code key}에, 예전 키를 {@code previous-keys}에 둔다.
 *       복호화는 현재 키 → 이전 키 순서로 시도한다. GCM 인증 태그가 맞지 않으면 다른 키이므로 다음 키로 넘어간다.</li>
 * </ul>
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-01-06      Jinhong Min      최초 생성 (auth-service)
 * 2026-12-09      Claude          nova-persistence 공통 빈으로 이동, 키 교체 지원
 * 2026-12-23      Jinhong Min      salt 환경 변수가 없으면(${...} 그대로) 시작 실패
 * ==============================================
 */
public class EncryptionProvider {

    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int TAG_LENGTH_BIT = 128;
    private static final int IV_LENGTH_BYTE = 12;
    private static final int KEY_LENGTH_BYTE = 32;

    private final SecureRandom secureRandom = new SecureRandom();
    private final SecretKey currentKey;
    private final List<SecretKey> decryptionKeys;
    private final byte[] hashSalt;

    public EncryptionProvider(EncryptionProperties properties) {
        // salt 가 잘못된 채 시작하면 그 값으로 해시가 저장되고, 나중에 고치면 기존 회원을 찾을 수 없다
        String salt = SecretUtils.require(properties.salt(), "nova.secret.encryption.salt");
        this.currentKey = toKey(properties.key(), "nova.secret.encryption.key");

        List<SecretKey> keys = new ArrayList<>();
        keys.add(currentKey);
        for (int i = 0; i < properties.previousKeys().size(); i++) {
            keys.add(toKey(properties.previousKeys().get(i), "nova.secret.encryption.previous-keys[" + i + "]"));
        }
        this.decryptionKeys = List.copyOf(keys);
        this.hashSalt = salt.getBytes(StandardCharsets.UTF_8);
    }

    /**
     * 양방향 암호화. 항상 현재 키를 사용하고, 호출할 때마다 새 IV를 만든다(같은 평문도 결과가 매번 다르다).
     * 검색이 필요한 값은 {@link #hashForSearch(String)}를 함께 저장한다.
     */
    public String encrypt(String plainText) {
        if (plainText == null) {
            return null;
        }
        try {
            byte[] iv = new byte[IV_LENGTH_BYTE];
            secureRandom.nextBytes(iv);

            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(Cipher.ENCRYPT_MODE, currentKey, new GCMParameterSpec(TAG_LENGTH_BIT, iv));
            byte[] cipherText = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));

            return Base64.getEncoder().encodeToString(
                    ByteBuffer.allocate(iv.length + cipherText.length).put(iv).put(cipherText).array());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("암호화에 실패했습니다.", e);
        }
    }

    /**
     * 양방향 복호화. 현재 키 → 이전 키 순서로 시도한다.
     *
     * @throws IllegalStateException 형식이 잘못됐거나 어떤 키로도 풀 수 없을 때 (예외 메시지에 데이터를 넣지 않는다)
     */
    public String decrypt(String encryptedText) {
        if (encryptedText == null) {
            return null;
        }
        byte[] decoded;
        try {
            decoded = Base64.getDecoder().decode(encryptedText);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("복호화에 실패했습니다: Base64 형식이 아닙니다.");
        }
        if (decoded.length <= IV_LENGTH_BYTE) {
            throw new IllegalStateException("복호화에 실패했습니다: 암호문 길이가 올바르지 않습니다.");
        }

        GCMParameterSpec gcmSpec = new GCMParameterSpec(TAG_LENGTH_BIT, decoded, 0, IV_LENGTH_BYTE);
        for (SecretKey key : decryptionKeys) {
            try {
                Cipher cipher = Cipher.getInstance(ALGORITHM);
                cipher.init(Cipher.DECRYPT_MODE, key, gcmSpec);
                byte[] plain = cipher.doFinal(decoded, IV_LENGTH_BYTE, decoded.length - IV_LENGTH_BYTE);
                return new String(plain, StandardCharsets.UTF_8);
            } catch (AEADBadTagException e) {
                // 이 키로 암호화된 값이 아니다 → 다음 키로 시도
            } catch (GeneralSecurityException e) {
                throw new IllegalStateException("복호화에 실패했습니다.", e);
            }
        }
        throw new IllegalStateException("복호화에 실패했습니다: 설정된 어떤 키로도 풀 수 없습니다.");
    }

    /**
     * 검색·중복 검사용 단방향 해시. SHA-256(salt + 평문)을 16진수 문자열(64자)로 돌려준다.
     * 같은 평문은 항상 같은 값이 나오므로 DB 인덱스로 찾을 수 있다.
     */
    public String hashForSearch(String plainText) {
        if (plainText == null) {
            return null;
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(hashSalt);
            return HexFormat.of().formatHex(digest.digest(plainText.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("해시 생성에 실패했습니다.", e);
        }
    }

    private static SecretKey toKey(String key, String propertyName) {
        if (key == null || key.getBytes(StandardCharsets.UTF_8).length != KEY_LENGTH_BYTE) {
            // 키 값은 메시지에 넣지 않는다
            throw new IllegalArgumentException(propertyName + "는 UTF-8 기준 정확히 32바이트(AES-256)여야 합니다.");
        }
        return new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8), "AES");
    }
}
