package com.nova.anonymousplanet.auth.signup.sample;

import com.nova.anonymousplanet.auth.dto.v1.command.UserAuthCommand;
import com.nova.anonymousplanet.auth.entity.UserEntity;
import com.nova.anonymousplanet.auth.repository.UserRepository;
import com.nova.anonymousplanet.auth.service.UserAuthService;
import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 샘플 관리자 4명과 회원 60명의 계정을 만든다. 이름과 연락처는 모두 지어낸 값이다.
 * 회원 번호별 상태(정상·승인 대기·반려·제재·탈퇴)는 member 의 SampleDataCreator 와 같아야 한다.
 */
@Slf4j
@RequiredArgsConstructor
public class SampleAccountCreator {

    static final int MEMBER_COUNT = 60;
    private static final int NORMAL_COUNT = 48;
    private static final int SANCTIONED_FROM = 55;
    private static final int WITHDRAWN_FROM = 58;

    private static final String[] FAMILY_NAMES = {"김", "이", "박", "최", "정", "강", "조", "윤", "장", "임", "한"};
    private static final String[] GIVEN_NAMES = {"하늘", "가람", "다온", "라온", "마루", "바다", "새벽", "아람", "이든", "초롱", "한결", "해솔", "보람"};
    private static final String[][] REGIONS = {{"서울", "강남구"}, {"서울", "마포구"}, {"경기", "성남시"}, {"서울", "송파구"}, {"인천", "연수구"}, {"부산", "해운대구"}, {"경기", "수원시"}};

    private final UserAuthService userAuthService;
    private final UserRepository userRepository;
    private final EncryptionProvider encryptionProvider;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbcTemplate;
    private final Clock clock;

    /** 이미 만들었으면 아무것도 하지 않는다. 중간에 실패하면 모두 취소된다 */
    @Transactional
    public void create(String password) {
        if (userRepository.existsByEmailHash(encryptionProvider.hashForSearch(email(0)))) {
            log.info("샘플 계정이 이미 있어 건너뜀");
            return;
        }
        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
        createAdmins(passwordEncoder.encode(password));
        for (int i = 0; i < MEMBER_COUNT; i++) {
            createMember(i, password, now);
        }
        log.info("샘플 계정을 만들었습니다: 회원 {}명. member 서비스를 켜면 프로필과 활동이 만들어집니다", MEMBER_COUNT);
    }

    static String email(int index) {
        return "member%02d@example.com".formatted(index + 1);
    }

    private void createAdmins(String encodedPassword) {
        Map<UserRoleCode, String> loginIds = new LinkedHashMap<>();
        loginIds.put(UserRoleCode.SYSTEM, "samplesuper");
        loginIds.put(UserRoleCode.ADMIN, "sampleadmin");
        loginIds.put(UserRoleCode.MANAGER, "samplemanager");
        loginIds.put(UserRoleCode.ANALYST, "sampleanalyst");
        loginIds.forEach((role, loginId) -> {
            String uuid = UUID.randomUUID().toString();
            String noContact = encryptionProvider.encrypt(UserEntity.noContact(uuid));
            UserEntity admin = UserEntity.createAdminUser(uuid, loginId, encodedPassword, role);
            admin.registerPrivacy(new UserAuthCommand.UserPrivacyCommand(noContact, noContact, null,
                    encryptionProvider.encrypt("샘플 " + role.getDesc()), encryptionProvider.hashForSearch("샘플 " + role.getDesc()), encryptionProvider.encrypt("-"),
                    encryptionProvider.hashForSearch("-"), encryptionProvider.encrypt("-")));
            userRepository.save(admin);
        });
    }

    private void createMember(int i, String password, LocalDateTime now) {
        boolean match = i % 4 >= 2;
        String[] region = REGIONS[i % REGIONS.length];
        LocalDateTime joinedAt = joinedAt(i, now);
        LocalDate birthDate = now.toLocalDate().minusYears(match ? 27 + i * 7 % 16 : 20 + i * 5 % 10).minusDays(30 + i * 11L % 300);
        // 가입 API 를 거치지 않으므로 가입 이벤트와 환영 메일은 나가지 않는다
        UserEntity user = userAuthService.register(new UserAuthCommand.RegisterCommand(email(i), password,
                FAMILY_NAMES[i % FAMILY_NAMES.length] + GIVEN_NAMES[i % GIVEN_NAMES.length], "0100000%04d".formatted(i + 1),
                "sample-ci-%02d".formatted(i + 1), region[0], region[1], birthDate, i % 2 == 0 ? GenderCode.MALE : GenderCode.FEMALE,
                YesNoCode.YES, YesNoCode.YES, YesNoCode.YES, i % 3 == 0 ? YesNoCode.YES : YesNoCode.NO));
        if (i >= NORMAL_COUNT && i < SANCTIONED_FROM) {
            user.waitForApproval();
        } else if (i >= SANCTIONED_FROM && i < WITHDRAWN_FROM) {
            user.suspendUntil("샘플 제재", now.minusDays(2), now.plusDays(13));
        } else if (i >= WITHDRAWN_FROM) {
            user.withdraw(now.minusDays(3L * (i - WITHDRAWN_FROM + 1)));
        }
        userRepository.flush();
        // 가입 일시는 저장할 때 자동으로 들어가므로 저장한 뒤에 고친다
        LocalDateTime recent = now.minusHours(user.getId() % 60);
        jdbcTemplate.update("UPDATE tb_user SET created_at = ?, last_login_at = ? WHERE user_id = ?",
                joinedAt, recent.isBefore(joinedAt) ? joinedAt : recent, user.getId());
    }

    /** 최근 30일에 나눠 가입한다. 직접 로그인해 볼 앞의 4명은 가장 먼저, 승인 대기 회원은 최근에 가입한다 */
    private static LocalDateTime joinedAt(int i, LocalDateTime now) {
        if (i < 4 || i >= SANCTIONED_FROM) {
            return now.minusDays(29).plusHours(i % 4);
        }
        return i < NORMAL_COUNT ? now.minusDays(3 + i * i % 26).minusHours(i % 10) : now.minusHours(8L + (i - NORMAL_COUNT) * 9L);
    }
}
