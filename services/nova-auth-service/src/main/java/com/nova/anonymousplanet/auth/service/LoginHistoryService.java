package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.core.constant.LogContextCode;
import com.nova.anonymousplanet.auth.entity.UserLoginHistoryEntity;
import com.nova.anonymousplanet.auth.repository.UserLoginHistoryRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : LoginHistoryService
 * author : Jinhong Min
 * date : 2027-01-01
 * description : 회원이 로그인할 때 접속 기록을 남긴다. 기기 종류·앱 버전·IP 는 요청 헤더에서 읽는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-01      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
public class LoginHistoryService {

    private final UserLoginHistoryRepository repository;
    private final Clock clock;

    /** 로그인과 같은 트랜잭션에서 부른다 */
    public void record(Long userId, String deviceId) {
        HttpServletRequest request = RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes ? attributes.getRequest() : null;
        repository.save(new UserLoginHistoryEntity(userId, LocalDateTime.now(clock), deviceId,
                header(request, LogContextCode.DEVICE_TYPE, 30), header(request, LogContextCode.APP_VERSION, 30),
                // X-Client-IP 는 게이트웨이만 넣는다 (클라이언트가 보낸 값은 지운다)
                header(request, LogContextCode.CLIENT_IP, 45)));
    }

    @Transactional(readOnly = true)
    public Page<Object[]> findDays(Long userId, int page, int size) {
        return repository.findDays(userId, PageRequest.of(page, size));
    }

    @Transactional(readOnly = true)
    public List<UserLoginHistoryEntity> findByDate(Long userId, LocalDate date) {
        return repository.findByUserIdAndLoggedAtGreaterThanEqualAndLoggedAtLessThanOrderByIdDesc(userId, date.atStartOfDay(), date.plusDays(1).atStartOfDay());
    }

    public void deleteAll(Long userId) {
        repository.deleteAllByUserId(userId);
    }

    private static String header(HttpServletRequest request, LogContextCode code, int max) {
        String value = request == null ? null : request.getHeader(code.getHeaderKey());
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.length() > max ? value.substring(0, max) : value;
    }
}
