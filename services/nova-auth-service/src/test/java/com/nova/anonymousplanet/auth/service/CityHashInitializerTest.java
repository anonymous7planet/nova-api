package com.nova.anonymousplanet.auth.service;

import org.springframework.transaction.support.TransactionOperations;
import org.springframework.context.ApplicationEventPublisher;
import com.nova.anonymousplanet.auth.repository.UserPrivacyRepository;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Limit;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : CityHashInitializerTest
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 시/도 해시 채우기 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
class CityHashInitializerTest {

    private final UserPrivacyRepository repository = mock(UserPrivacyRepository.class);
    private final EncryptionProvider encryption = mock(EncryptionProvider.class);

    @Test
    @DisplayName("해시가 없는 회원을 끝까지 채우고, 값이 깨진 회원은 건너뛴다")
    void fill() {
        Limit limit = Limit.of(CityHashInitializer.BATCH);
        when(repository.findWithoutCityHash(0L, limit)).thenReturn(List.of(new UserPrivacyRepository.City(3L, "broken"), new UserPrivacyRepository.City(5L, "enc")));
        when(repository.findWithoutCityHash(5L, limit)).thenReturn(List.of(new UserPrivacyRepository.City(8L, "enc")));
        when(repository.findWithoutCityHash(8L, limit)).thenReturn(List.of());
        when(encryption.decrypt("broken")).thenThrow(new IllegalStateException("깨진 값"));
        when(encryption.decrypt("enc")).thenReturn("서울");
        when(encryption.hashForSearch("서울")).thenReturn("hash");

        ApplicationEventPublisher events = mock(ApplicationEventPublisher.class);
        new CityHashInitializer(repository, encryption, events, TransactionOperations.withoutTransaction()).fill();

        verify(repository, never()).fillCityHash(eq(3L), any(), any());
        verify(repository).fillCityHash(5L, "enc", "hash");
        verify(repository).fillCityHash(8L, "enc", "hash");
        verify(events).publishEvent(new AccountEvent.CityHashFilled(5L, "enc", "hash"));
        verify(events).publishEvent(new AccountEvent.CityHashFilled(8L, "enc", "hash"));
        verifyNoMoreInteractions(events);
    }
}
