package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.dto.v1.UserAuthDto;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.sample.constant.BloodTypeCode;
import com.nova.anonymousplanet.sample.constant.EducationLevelCode;
import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.sample.constant.JobCategoryCode;
import com.nova.anonymousplanet.sample.constant.LoginProviderCode;
import com.nova.anonymousplanet.sample.constant.MbtiCode;
import com.nova.anonymousplanet.sample.constant.ReligionCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.messaging.schema.email.EmailSendEvent;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import com.nova.anonymousplanet.auth.exception.user.DuplicateEmailException;
import com.nova.anonymousplanet.sample.event.UserEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** UserAuthService.signup 단위 테스트 */
@ExtendWith(MockitoExtension.class)
class UserSignupTest {

    @Mock private UserRepository userRepository;
    @Mock private TokenService tokenService;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private EncryptionProvider encryptionProvider;
    @Mock private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private UserAuthService userAuthService;

    private static UserAuthDto.SignupRequest request() {
        YesNoCode yes = YesNoCode.values()[0];
        return new UserAuthDto.SignupRequest(
                "user@example.com", "Password1!", "Password1!", "홍길동", "01012345678", "test-ci", "서울", "강남구",
                LocalDate.of(1990, 1, 1), GenderCode.values()[0], MbtiCode.values()[0], BloodTypeCode.values()[0],
                new BigDecimal("175.5"), EducationLevelCode.values()[0], "초", "중", "고", null, null,
                JobCategoryCode.values()[0], "개발자", ReligionCode.values()[0],
                yes, 0, null, yes, 0.0, null, yes, yes, yes, yes, LoginProviderCode.values()[0]);
    }

    @Test
    @DisplayName("개인정보는 각자 자기 값으로 암호화해 저장한다 (시/도에 CI가 들어가지 않는다)")
    void privacyFields() {
        when(encryptionProvider.hashForSearch(any())).thenAnswer(i -> "hash:" + i.getArgument(0));
        when(encryptionProvider.encrypt(any())).thenAnswer(i -> "enc:" + i.getArgument(0));
        when(passwordEncoder.encode("Password1!")).thenReturn("encoded");

        userAuthService.signup(request());

        ArgumentCaptor<UserEntity> saved = ArgumentCaptor.forClass(UserEntity.class);
        verify(userRepository).save(saved.capture());
        assertThat(saved.getValue().getPrivacy())
                .extracting("email", "phoneNumber", "ci", "name", "city", "district")
                .containsExactly("enc:user@example.com", "enc:01012345678", "enc:test-ci", "enc:홍길동", "enc:서울", "enc:강남구");
    }

    @Test
    @DisplayName("가입하면 저장한 회원의 uuid와 이메일로 가입 이벤트를 한 번 알린다")
    void publishesRegistered() {
        userAuthService.signup(request());

        ArgumentCaptor<UserEntity> saved = ArgumentCaptor.forClass(UserEntity.class);
        ArgumentCaptor<Object> event = ArgumentCaptor.forClass(Object.class);
        verify(userRepository).save(saved.capture());
        verify(eventPublisher).publishEvent(event.capture());
        assertThat(event.getValue()).isInstanceOfSatisfying(UserEvent.Registered.class, registered -> {
            assertThat(registered.userUuid()).isNotBlank().isEqualTo(saved.getValue().getUuid());
            assertThat(registered.email()).isEqualTo("user@example.com");
            assertThat(registered.registeredAt()).isNotNull();
        });
    }

    @Test
    @DisplayName("이미 가입한 사람이면 가입 이벤트를 알리지 않는다")
    void doesNotPublishWhenDuplicated() {
        when(userRepository.existsByCiHash(any())).thenReturn(true);

        assertThatThrownBy(() -> userAuthService.signup(request())).isInstanceOf(DuplicateEmailException.class);

        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    @SuppressWarnings("deprecation")
    @DisplayName("가입 축하 메일 이벤트에는 템플릿이 쓰는 email만 담는다")
    void welcomeEmailHasOnlyEmail() {
        EmailSendEvent event = UserAuthService.welcomeEmail("user@example.com");

        assertThat(event.email()).isEqualTo("user@example.com");
        assertThat(event.variables()).containsOnlyKeys("email");
    }
}
