package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.entity.UserPrivacyEntity;
import com.nova.anonymousplanet.auth.messaging.AuthEmail;
import com.nova.anonymousplanet.messaging.producer.EmailEventProducer;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.core.exception.NovaApplicationException;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@DisplayName("회원 비밀번호 초기화 (MemberPasswordResetService)")
class MemberPasswordResetServiceTest {

    private final UserRepository users = mock(UserRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final EncryptionProvider encryption = mock(EncryptionProvider.class);
    private final LoginAttemptService attempts = mock(LoginAttemptService.class);
    private final TokenService tokens = mock(TokenService.class);
    private final EmailEventProducer emails = mock(EmailEventProducer.class);
    private final MemberPasswordResetService service = new MemberPasswordResetService(users, encoder, encryption, attempts, tokens, emails);

    private static UserInfo operator(UserRoleCode role) {
        return new UserInfo(1L, "operator", role, UserStatusCode.NORMAL, "127.0.0.1");
    }

    private UserEntity member(String password) {
        UserEntity user = mock(UserEntity.class);
        UserPrivacyEntity privacy = mock(UserPrivacyEntity.class);
        when(privacy.getEmail()).thenReturn("enc");
        when(user.getEmailHash()).thenReturn("hash");
        when(user.getPrivacy()).thenReturn(privacy);
        when(user.getUuid()).thenReturn("member");
        when(user.getRole()).thenReturn(UserRoleCode.USER);
        when(user.getStatus()).thenReturn(UserStatusCode.NORMAL);
        when(user.getPassword()).thenReturn(password);
        when(users.findByUuid("member")).thenReturn(Optional.of(user));
        return user;
    }

    @Test
    @DisplayName("비밀번호를 바꾸고 잠금 해제·전체 로그아웃·메일을 한다")
    void reset() {
        UserEntity user = member("old");
        when(encoder.encode(any())).thenReturn("random");
        when(encryption.decrypt("enc")).thenReturn("a@b.com");

        service.reset(operator(UserRoleCode.ADMIN), "member", "요청");

        verify(user).changePassword("random");
        verify(attempts).unlock("hash");
        verify(tokens).logoutAll("member");
        verify(emails).send("a@b.com", AuthEmail.PASSWORD_RESET_BY_ADMIN, Map.of());
    }

    @Test
    @DisplayName("매니저는 못 하고, 비밀번호 없는 계정은 바꾸지 않는다")
    void rejected() {
        UserEntity social = member(null);
        assertThatThrownBy(() -> service.reset(operator(UserRoleCode.MANAGER), "member", "요청")).isInstanceOf(NovaApplicationException.class);
        assertThatThrownBy(() -> service.reset(operator(UserRoleCode.ADMIN), "member", "요청")).isInstanceOf(NovaApplicationException.class);
        verify(social, never()).changePassword(any());
        verifyNoInteractions(tokens, emails);
    }
}
