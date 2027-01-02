package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.repository.UserPrivacyRepository;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Limit;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NameHashInitializerTest {

    private final UserPrivacyRepository repository = mock(UserPrivacyRepository.class);
    private final EncryptionProvider encryption = mock(EncryptionProvider.class);

    @Test
    @DisplayName("해시가 없는 회원을 끝까지 채우고, 값이 깨진 회원은 건너뛴다")
    void fill() {
        Limit limit = Limit.of(NameHashInitializer.BATCH);
        when(repository.findWithoutNameHash(0L, limit)).thenReturn(List.of(new UserPrivacyRepository.Name(3L, "broken"), new UserPrivacyRepository.Name(5L, "enc")));
        when(repository.findWithoutNameHash(5L, limit)).thenReturn(List.of());
        when(encryption.decrypt("broken")).thenThrow(new IllegalStateException("깨진 값"));
        when(encryption.decrypt("enc")).thenReturn(" 홍길동 ");
        when(encryption.hashForSearch("홍길동")).thenReturn("hash");

        new NameHashInitializer(repository, encryption).fill();

        verify(repository, never()).fillNameHash(eq(3L), any());
        verify(repository).fillNameHash(5L, "hash");
    }
}
