package com.nova.anonymousplanet.auth.signup.service;

import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.auth.service.UserAuthService;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@DisplayName("저장된 사는 곳 옮기기")
class RegionNormalizerTest {

    private final UserRepository users = mock(UserRepository.class);
    private final UserAuthService auth = mock(UserAuthService.class);
    private final EncryptionProvider encryption = mock(EncryptionProvider.class);

    private static UserRepository.StoredAddress stored(Long id, String city, String district) {
        UserRepository.StoredAddress address = mock(UserRepository.StoredAddress.class);
        when(address.getUserId()).thenReturn(id);
        when(address.getCity()).thenReturn(city);
        when(address.getDistrict()).thenReturn(district);
        return address;
    }

    @Test
    @DisplayName("맞출 수 있는 값만 바꾼다. 이미 맞거나 알 수 없는 값은 그대로 둔다")
    void normalize() {
        List<UserRepository.StoredAddress> addresses = List.of(
                stored(1L, "서울", "마포"), stored(2L, "서울", "마포구"), stored(3L, "인천", "서구"), stored(4L, "인천광역시", "서구"));
        when(users.findStoredAddresses()).thenReturn(addresses);
        when(encryption.decrypt(anyString())).thenAnswer(call -> call.getArgument(0));

        new RegionNormalizer(users, auth, encryption).normalizeAll();

        verify(auth).changeAddress(1L, "서울", "마포구");
        verify(auth).changeAddress(4L, "인천", "서구");
        verifyNoMoreInteractions(auth);
    }
}
