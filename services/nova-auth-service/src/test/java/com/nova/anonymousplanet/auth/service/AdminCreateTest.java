package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.dto.v1.AdminAccountDto;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.exception.user.DuplicateLoginIdException;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import com.nova.anonymousplanet.core.util.RegexUtils;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.security.xss.XssUtils;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : AdminCreateTest
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 계정 추가와 초기 비밀번호 자동 생성 테스트
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@ExtendWith(MockitoExtension.class)
class AdminCreateTest {

    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private EncryptionProvider encryptionProvider;
    @Mock private AdminAccountLimitService adminAccountLimitService;

    @InjectMocks
    private UserAuthService service;

    private static UserInfo creator(UserRoleCode role) {
        return new UserInfo(1L, "creator-uuid", role, UserStatusCode.NORMAL, "127.0.0.1");
    }

    private static AdminAccountDto.CreateRequest request(String loginId) {
        return new AdminAccountDto.CreateRequest(loginId, " 김매니저 ", UserRoleCode.MANAGER);
    }

    @Test
    @DisplayName("그 권한의 자리가 없으면 409이고 저장하지 않는다")
    void noSeat() {
        org.mockito.Mockito.doThrow(new com.nova.anonymousplanet.auth.exception.user.AdminAccountLimitException())
                .when(adminAccountLimitService).checkSeat(UserRoleCode.MANAGER);

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.createAdmin(creator(UserRoleCode.SYSTEM), request("planet02")))
                .isInstanceOf(com.nova.anonymousplanet.auth.exception.user.AdminAccountLimitException.class);
        org.mockito.Mockito.verifyNoInteractions(userRepository);
    }

    @Test
    @DisplayName("ADMIN 이 추가하면 소문자 아이디로 저장하고, 규칙에 맞는 초기 비밀번호를 한 번 돌려준다 (저장은 인코딩)")
    void creates() {
        when(passwordEncoder.encode(any())).thenAnswer(i -> "encoded:" + i.getArgument(0));
        when(encryptionProvider.encrypt(any())).thenAnswer(i -> "enc:" + i.getArgument(0));

        AdminAccountDto.CreateResponse response = service.createAdmin(creator(UserRoleCode.SYSTEM), request("Planet02"));

        ArgumentCaptor<UserEntity> saved = ArgumentCaptor.forClass(UserEntity.class);
        verify(userRepository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getLoginId()).isEqualTo("planet02");
        assertThat(saved.getValue().getRole()).isEqualTo(UserRoleCode.MANAGER);
        assertThat(saved.getValue().getPassword()).isEqualTo("encoded:" + response.initialPassword());
        assertThat(saved.getValue().isPasswordChangeNeeded()).as("처음 로그인할 때 바꿔야 한다").isTrue();
        assertThat(saved.getValue().getPrivacy().getName()).isEqualTo("enc:김매니저");
        assertThat(response.loginId()).isEqualTo("planet02");
        assertThat(RegexUtils.isValidPassword(response.initialPassword())).isTrue();
        assertThat(response.toString()).doesNotContain(response.initialPassword());
    }

    @Test
    @DisplayName("아이디를 보내지 않으면 규칙에 맞는 아이디를 만들고, 겹치면 다시 만든다")
    void generatesLoginId() {
        when(userRepository.existsByLoginId(any())).thenReturn(true, false);

        String loginId = service.createAdmin(creator(UserRoleCode.SYSTEM), request(null)).loginId();

        assertThat(loginId).startsWith("admin");
        assertThat(RegexUtils.isAdminId(loginId)).isTrue();
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(value = UserRoleCode.class, names = "SYSTEM", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("최고관리자가 아니면 403이고 만들지 않는다")
    void onlyAdmin(UserRoleCode role) {
        assertThatThrownBy(() -> service.createAdmin(creator(role), request("planet02"))).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.createAdmin(null, request("planet02"))).isInstanceOf(ForbiddenException.class);
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("이미 쓰는 아이디면 409(AUTH-409-07). 동시에 추가해 DB에서 겹쳐도 같다")
    void duplicateLoginId() {
        when(userRepository.existsByLoginId("planet02")).thenReturn(true, false);
        assertThatThrownBy(() -> service.createAdmin(creator(UserRoleCode.SYSTEM), request("planet02"))).isInstanceOf(DuplicateLoginIdException.class);

        when(userRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("uk_user_login_id"));
        assertThatThrownBy(() -> service.createAdmin(creator(UserRoleCode.SYSTEM), request("planet02"))).isInstanceOf(DuplicateLoginIdException.class);
    }

    @RepeatedTest(200)
    @DisplayName("초기 비밀번호는 항상 비밀번호 규칙에 맞고 매번 다르다")
    void passwordAlwaysValid() {
        String password = InitialPasswordGenerator.generate();
        assertThat(RegexUtils.isValidPassword(password)).isTrue();
        assertThat(XssUtils.escape(password)).as("응답의 HTML 이스케이프를 거쳐도 글자가 바뀌지 않는다").isEqualTo(password);
        assertThat(password).hasSize(14).isNotEqualTo(InitialPasswordGenerator.generate());
    }
}
