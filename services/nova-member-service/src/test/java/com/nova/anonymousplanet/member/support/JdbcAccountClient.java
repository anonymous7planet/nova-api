package com.nova.anonymousplanet.member.support;

import com.nova.anonymousplanet.client.account.AccountInternalClient;
import com.nova.anonymousplanet.client.account.AccountInternalDto;
import com.nova.anonymousplanet.core.constant.LoginProviderCode;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.constant.UserStatusCode;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.member.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import com.nova.anonymousplanet.core.constant.GenderCode;
import com.nova.anonymousplanet.security.context.UserContext;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 통합 테스트용 내부 계정 API. 테스트 DB 의 계정 표를 읽고 쓰며, auth 가 Kafka 로 보낼 변경은 프로필 사본에 바로 반영한다.
 * auth 의 규칙은 auth 테스트가 확인하므로 여기서는 값만 바꾼다.
 */
public class JdbcAccountClient implements AccountInternalClient {

    /** 심사를 맡을 수 있는 계정. 비면 담당자를 정하지 않아 최고관리자만 처리한다 */
    public final java.util.List<AccountInternalDto.Reviewer> reviewers = new java.util.concurrent.CopyOnWriteArrayList<>(java.util.List.of());

    /** 부탁받은 심사 결과 메일 ({@code userId:승인:사유}) */
    public final java.util.List<String> reviewMails = new java.util.concurrent.CopyOnWriteArrayList<>();

    private final JdbcTemplate jdbc;
    private final EncryptionProvider encryption;

    public JdbcAccountClient(JdbcTemplate jdbc, EncryptionProvider encryption) {
        this.jdbc = jdbc;
        this.encryption = encryption;
    }

    private Map<String, Object> user(String where, Object value) {
        List<Map<String, Object>> rows = jdbc.queryForList("select * from tb_user where " + where + " = ?", value);
        if (rows.isEmpty()) {
            throw new UserNotFoundException();
        }
        return rows.getFirst();
    }

    private static LocalDateTime time(Object value) {
        return value instanceof Timestamp t ? t.toLocalDateTime() : (LocalDateTime) value;
    }

    private static AccountInternalDto.State state(Map<String, Object> u) {
        return new AccountInternalDto.State(((Number) u.get("user_id")).longValue(), (String) u.get("user_uuid"),
                code(UserRoleCode.class, u.get("role_code")), code(UserStatusCode.class, u.get("status_code")),
                time(u.get("suspended_at")), time(u.get("suspended_until")), time(u.get("withdrawn_at")), time(u.get("purged_at")));
    }

    private static <E extends Enum<E> & com.nova.anonymousplanet.core.constant.BaseEnum> E code(Class<E> type, Object value) {
        for (E e : type.getEnumConstants()) {
            if (e.getCode().equals(value)) {
                return e;
            }
        }
        return null;
    }

    @Override
    public AccountInternalDto.State getState(Long userId) {
        return state(user("user_id", userId));
    }

    @Override
    public AccountInternalDto.State getStateByUuid(String userUuid) {
        return state(user("user_uuid", userUuid));
    }

    private void copyStatus(Long userId) {
        jdbc.update("update tb_user_profile p join tb_user u on u.user_id = p.user_id set p.account_status_code = u.status_code, p.withdrawn_at = u.withdrawn_at where p.user_id = ?", userId);
    }

    @Override
    public void suspend(Long userId, AccountInternalDto.SuspendRequest request) {
        jdbc.update("update tb_user set status_code = ?, active_yn = 'N', suspended_reason = ?, suspended_at = ?, suspended_until = ? where user_id = ?",
                UserStatusCode.SUSPENDED.getCode(), request.reason(), request.startedAt(), request.until(), userId);
        copyStatus(userId);
    }

    private void activate(Long userId) {
        jdbc.update("update tb_user set status_code = ?, active_yn = 'Y', suspended_reason = null, suspended_at = null, suspended_until = null where user_id = ?",
                UserStatusCode.NORMAL.getCode(), userId);
        copyStatus(userId);
    }

    @Override
    public void resume(Long userId) {
        activate(userId);
    }

    @Override
    public void approve(Long userId) {
        activate(userId);
    }

    @Override
    public AccountInternalDto.Reviewers getReviewers() {
        return new AccountInternalDto.Reviewers(java.util.List.copyOf(reviewers));
    }

    @Override
    public void sendReviewMail(Long userId, AccountInternalDto.ReviewMailRequest request) {
        reviewMails.add(userId + ":" + request.approved() + ":" + request.reason());
    }

    @Override
    public void blockSignup(Long userId) {
    }

    @Override
    public void unblockSignup(Long userId) {
    }

    @Override
    public void increaseReportCount(Long userId) {
        jdbc.update("update tb_user set report_count = report_count + 1 where user_id = ?", userId);
    }

    @Override
    public AccountInternalDto.UserIds findPurgeTargets(AccountInternalDto.PurgeTargetRequest request) {
        List<Long> ids = jdbc.queryForList("select user_id from tb_user where user_id > ? and role_code = ? and status_code = ? and withdrawn_at < ? order by user_id",
                Long.class, request.afterId(), UserRoleCode.USER.getCode(), UserStatusCode.WITHDRAWN.getCode(), request.withdrawnBefore());
        return new AccountInternalDto.UserIds(ids.stream()
                .filter(id -> jdbc.queryForObject("select count(*) from tb_user where user_id = ? and (purged_at is null or ci_hash is not null)", Integer.class, id) > 0)
                .limit(request.size()).toList());
    }

    @Override
    public void purge(Long userId, AccountInternalDto.PurgeRequest request) {
        jdbc.update("update tb_user set purged_at = coalesce(purged_at, ?), password = null where user_id = ?", LocalDateTime.now(), userId);
        jdbc.update("delete from tb_user_privacy where user_id = ?", userId);
        if (request.releaseIdentity()) {
            jdbc.update("update tb_user set email_hash = concat('released:', user_id), phone_number_hash = concat('released:', user_id), ci_hash = null where user_id = ?", userId);
        }
    }

    private Map<String, Object> privacy(Long userId) {
        List<Map<String, Object>> rows = jdbc.queryForList("select * from tb_user_privacy where user_id = ?", userId);
        return rows.isEmpty() ? null : rows.getFirst();
    }

    private String decrypt(Map<String, Object> row, String column) {
        return row == null || row.get(column) == null ? null : encryption.decrypt((String) row.get(column));
    }

    private static String maskName(String name) {
        return name == null || name.length() < 2 ? name
                : name.charAt(0) + "*".repeat(Math.max(1, name.length() - 2)) + (name.length() > 2 ? name.substring(name.length() - 1) : "");
    }

    private AccountInternalDto.Account account(Map<String, Object> u, boolean masked) {
        Long id = ((Number) u.get("user_id")).longValue();
        Map<String, Object> p = privacy(id);
        String email = decrypt(p, "email");
        String phone = decrypt(p, "phoneNumber");
        String name = decrypt(p, "name");
        if (masked) { // 가리는 규칙 자체는 auth 테스트가 확인한다
            email = email == null ? null : email.substring(0, 2) + "****" + email.substring(email.indexOf('@'));
            phone = phone == null ? null : phone.substring(0, 3) + "-****-" + phone.substring(phone.length() - 4);
            name = maskName(name);
        }
        return new AccountInternalDto.Account((String) u.get("user_uuid"), email, name, phone, decrypt(p, "city"), decrypt(p, "district"),
                code(LoginProviderCode.class, u.get("login_provider")), yn(u, "terms_agreed_yn"), yn(u, "privacy_agreed_yn"),
                yn(u, "location_agreed_yn"), yn(u, "marketing_agreed_yn"));
    }

    private static YesNoCode yn(Map<String, Object> u, String column) {
        return code(YesNoCode.class, u.get(column));
    }

    @Override
    public AccountInternalDto.Detail getDetail(Long userId) {
        Map<String, Object> u = user("user_id", userId);
        return new AccountInternalDto.Detail(account(u, true), (String) u.get("suspended_reason"), time(u.get("suspended_at")),
                time(u.get("suspended_until")), time(u.get("purged_at")));
    }

    @Override
    public AccountInternalDto.Names getLoginIds(Collection<Long> userIds) {
        Map<Long, String> names = new LinkedHashMap<>();
        for (Long id : userIds) {
            if (id != null) {
                jdbc.queryForList("select login_id from tb_user where user_id = ? and login_id is not null", String.class, id)
                        .forEach(loginId -> names.put(id, loginId));
            }
        }
        return new AccountInternalDto.Names(names);
    }

    @Override
    public AccountInternalDto.PastAccounts getPastAccounts(Long userId) {
        return new AccountInternalDto.PastAccounts(java.util.List.of());
    }

    @Override
    public AccountInternalDto.StatusHistory getStatusHistory(Long userId) {
        return new AccountInternalDto.StatusHistory(java.util.List.of(new AccountInternalDto.StatusChange(
                java.time.LocalDateTime.of(2027, 1, 1, 10, 0), null, com.nova.anonymousplanet.core.constant.UserStatusCode.PENDING, null, null)));
    }

    public AccountInternalDto.Names getName(Long userId) {
        Map<String, Object> p = privacy(userId);
        return new AccountInternalDto.Names(p == null ? Map.of() : Map.of(userId, decrypt(p, "name")));
    }

    @Override
    public AccountInternalDto.AccessDays getAccessDays(Long userId, int page, int size) {
        return new AccountInternalDto.AccessDays(java.util.List.of(new AccountInternalDto.AccessDay(
                java.time.LocalDate.of(2027, 1, 1), 1, java.time.LocalDateTime.of(2027, 1, 1, 10, 0))), 1);
    }

    @Override
    public AccountInternalDto.AccessLogs getAccessLogs(Long userId, java.time.LocalDate date) {
        return new AccountInternalDto.AccessLogs(java.util.List.of(new AccountInternalDto.AccessLog(
                date.atTime(10, 0), "phone", "ANDROID", "1.0.0", "10.0.0.1")));
    }

    @Override
    public AccountInternalDto.Names getMaskedNames(Collection<Long> userIds) {
        Map<Long, String> names = new LinkedHashMap<>();
        for (Long id : userIds) {
            Map<String, Object> p = id == null ? null : privacy(id);
            if (p != null) {
                names.put(id, maskName(decrypt(p, "name")));
            }
        }
        return new AccountInternalDto.Names(names);
    }

    @Override
    public AccountInternalDto.UserIds findByName(AccountInternalDto.NameRequest request) {
        return new AccountInternalDto.UserIds(jdbc.queryForList("select * from tb_user_privacy").stream()
                .filter(row -> request.name().strip().equals(decrypt(row, "name")))
                .map(row -> ((Number) row.get("user_id")).longValue())
                .toList());
    }

    @Override
    public AccountInternalDto.UserIds findByContact(AccountInternalDto.ContactRequest request) {
        String value = request.contact().trim();
        String hash = encryption.hashForSearch(value.contains("@") ? value : value.replaceAll("[-\\s]", ""));
        return new AccountInternalDto.UserIds(jdbc.queryForList("select user_id from tb_user where role_code = ? and (email_hash = ? or phone_number_hash = ?)",
                Long.class, UserRoleCode.USER.getCode(), hash, hash));
    }

    @Override
    public AccountInternalDto.Account getMyAccount() {
        return account(user("user_id", UserContext.getUserInfo().userId()), false);
    }

    @Override
    public void changeMyAddress(AccountInternalDto.AddressRequest request) {
        Long userId = UserContext.getUserInfo().userId();
        String hash = encryption.hashForSearch(request.city());
        jdbc.update("update tb_user_privacy set city = ?, city_hash = ?, district = ? where user_id = ?",
                encryption.encrypt(request.city()), hash, encryption.encrypt(request.district()), userId);
        jdbc.update("update tb_user_profile p join tb_user_privacy v on v.user_id = p.user_id set p.city = v.city, p.city_hash = v.city_hash, p.district = v.district where p.user_id = ?", userId);
    }

    @Override
    public AccountInternalDto.ProfileSource getProfileSource(Long userId) {
        Map<String, Object> u = user("user_id", userId);
        Map<String, Object> p = privacy(userId);
        Object birth = u.get("birth_date");
        return new AccountInternalDto.ProfileSource(userId, (String) u.get("user_uuid"), code(UserStatusCode.class, u.get("status_code")),
                time(u.get("created_at")), time(u.get("last_login_at")), (String) p.get("city"), (String) p.get("city_hash"), (String) p.get("district"),
                code(GenderCode.class, u.get("gender")), birth instanceof java.sql.Date d ? d.toLocalDate() : (LocalDate) birth);
    }
}
