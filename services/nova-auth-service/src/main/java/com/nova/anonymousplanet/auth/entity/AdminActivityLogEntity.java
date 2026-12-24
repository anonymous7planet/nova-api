package com.nova.anonymousplanet.auth.entity;

import com.nova.anonymousplanet.auth.activity.ActivityChangesConverter;
import com.nova.anonymousplanet.core.constant.UserRoleCode;
import com.nova.anonymousplanet.core.model.activity.ActivityChange;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.entity
 * fileName : AdminActivityLogEntity
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 관리자 활동 기록 한 줄. 한 번 저장하면 바꾸지 않는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Entity
@Table(name = "tb_admin_activity_log")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AdminActivityLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "occurred_at", comment = "일시")
    private LocalDateTime occurredAt;

    @Column(name = "admin_uuid", comment = "관리자 uuid (없는 아이디로 로그인을 시도하면 NULL)")
    private String adminUuid;

    @Column(name = "admin_login_id", comment = "관리자 아이디 (그때의 값)")
    private String adminLoginId;

    @Column(name = "admin_role", comment = "관리자 권한 (그때의 값)")
    private UserRoleCode adminRole;

    @Column(name = "action", comment = "한 일 코드")
    private String action;

    @Column(name = "action_name", comment = "한 일 이름 (그때의 값)")
    private String actionName;

    @Column(name = "target", comment = "대상 (회원 uuid 또는 관리자 아이디)")
    private String target;

    @Column(name = "reason", comment = "사유")
    private String reason;

    @Convert(converter = ActivityChangesConverter.class)
    @Column(name = "changes", length = 2000, comment = "바꾸기 전/후 값 (JSON 배열)")
    private List<ActivityChange> changes;

    @Column(name = "http_method", comment = "HTTP 메서드")
    private String httpMethod;

    @Column(name = "path", comment = "주소 (물음표 뒤 조건은 빼고 저장)")
    private String path;

    @Column(name = "http_status", comment = "응답 상태")
    private int httpStatus;

    @Column(name = "error_code", comment = "실패했을 때의 오류 코드")
    private String errorCode;

    @Column(name = "ip_address", comment = "접속 IP")
    private String ipAddress;

    /** 칸보다 긴 값은 잘라서 저장한다 (너무 긴 값 때문에 기록이 빠지지 않게) */
    @Builder
    private AdminActivityLogEntity(LocalDateTime occurredAt, String adminUuid, String adminLoginId, UserRoleCode adminRole,
                                  String action, String actionName, String target, String reason, List<ActivityChange> changes,
                                  String httpMethod, String path, int httpStatus, String errorCode,
                                  String ipAddress) {
        this.occurredAt = occurredAt;
        this.adminUuid = cut(adminUuid, 40);
        this.adminLoginId = cut(adminLoginId, 20);
        this.adminRole = adminRole;
        this.action = cut(action, 50);
        this.actionName = cut(actionName, 100);
        this.target = cut(target, 40);
        this.reason = cut(reason, 200);
        this.changes = changes;
        this.httpMethod = cut(httpMethod, 10);
        this.path = cut(path, 300);
        this.httpStatus = httpStatus;
        this.errorCode = cut(errorCode, 30);
        this.ipAddress = cut(ipAddress, 45);
    }

    private static String cut(String value, int max) {
        if (value == null || value.length() <= max) {
            return value;
        }
        int end = Character.isHighSurrogate(value.charAt(max - 1)) ? max - 1 : max; // 이모지를 반으로 자르지 않는다
        return value.substring(0, end);
    }
}
