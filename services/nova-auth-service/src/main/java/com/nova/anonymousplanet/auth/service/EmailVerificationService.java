package com.nova.anonymousplanet.auth.service;

import com.nova.anonymousplanet.auth.configuration.properties.EmailVerificationProperties;
import com.nova.anonymousplanet.auth.constant.VerificationPurposeCode;
import com.nova.anonymousplanet.auth.exception.verification.ExpiredVerificationCodeException;
import com.nova.anonymousplanet.auth.exception.verification.InvalidVerificationCodeException;
import com.nova.anonymousplanet.auth.exception.verification.VerificationRequestLimitException;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.service
 * fileName : EmailVerificationService
 * author : Jinhong Min
 * date : 2026-12-23
 * description : 
 * 이메일 인증번호 발급·확인 (Redis). 메일을 보내는 일은 부르는 쪽이 한다.
 * - 이메일 해시로만 저장한다. 없는 이메일도 똑같이 처리해, 응답으로 가입 여부를 알 수 없게 한다.
 * - 번호를 새로 받으면 앞의 번호는 쓸 수 없다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-23      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
@EnableConfigurationProperties(EmailVerificationProperties.class)
public class EmailVerificationService {

    static final String KEY_PREFIX = "auth:verify:";
    private static final Duration DAY = Duration.ofDays(1);
    private static final int CODE_BOUND = 1_000_000; // 6자리

    private final StringRedisTemplate redis;
    private final EmailVerificationProperties properties;
    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * 인증번호(6자리)를 새로 만든다. 요청이 너무 잦으면 429 (AUTH-429-01)
     */
    public String issue(VerificationPurposeCode purpose, String emailHash) {
        if (!Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(key(purpose, "wait", emailHash), "1", properties.resendInterval()))) {
            throw new VerificationRequestLimitException();
        }
        if (increment(key(purpose, "daily", emailHash), DAY) > properties.dailyLimit()) {
            throw new VerificationRequestLimitException();
        }

        String code = String.format("%06d", secureRandom.nextInt(CODE_BOUND));
        redis.delete(key(purpose, "attempt", emailHash));
        redis.opsForValue().set(key(purpose, "code", emailHash), code, properties.expiration());
        return code;
    }

    /**
     * 인증번호가 맞는지 확인한다. 맞아도 번호는 남으므로, 처리를 마칠 때 {@link #consume}으로 버린다.
     * 틀리면 400(AUTH-400-04), 만료됐거나 입력 횟수를 넘겼으면 400(AUTH-400-05)
     */
    public void verify(VerificationPurposeCode purpose, String emailHash, String code) {
        String codeKey = key(purpose, "code", emailHash);
        String saved = redis.opsForValue().get(codeKey);
        if (saved == null) {
            throw new ExpiredVerificationCodeException();
        }
        // 비교하기 전에 센다. 동시에 여러 번 보내도 정한 횟수보다 많이 비교할 수 없다
        long attempts = increment(key(purpose, "attempt", emailHash), properties.expiration());
        if (attempts > properties.maxAttempts()) {
            redis.delete(codeKey);
            throw new ExpiredVerificationCodeException();
        }
        if (!MessageDigest.isEqual(saved.getBytes(StandardCharsets.UTF_8), code.getBytes(StandardCharsets.UTF_8))) {
            throw new InvalidVerificationCodeException();
        }
    }

    /**
     * 확인한 인증번호를 버린다. 이미 버린 번호면 400(AUTH-400-05): 같은 번호로 동시에 요청해도 한 번만 처리된다
     */
    public void consume(VerificationPurposeCode purpose, String emailHash) {
        if (!Boolean.TRUE.equals(redis.delete(key(purpose, "code", emailHash)))) {
            throw new ExpiredVerificationCodeException();
        }
    }

    /**
     * 인증번호를 확인하고 버린 뒤, 이 이메일을 인증했다는 확인증을 준다. 나중 요청(가입 등)에서 {@link #isValidTicket}으로 검사한다.
     */
    public String confirm(VerificationPurposeCode purpose, String emailHash, String code) {
        verify(purpose, emailHash, code);
        consume(purpose, emailHash);

        byte[] random = new byte[32];
        secureRandom.nextBytes(random);
        String ticket = Base64.getUrlEncoder().withoutPadding().encodeToString(random);
        redis.opsForValue().set(key(purpose, "ticket", emailHash), ticket, properties.ticketExpiration());
        return ticket;
    }

    /** 이 이메일로 받은 확인증이 맞는지. 다른 이메일의 확인증이거나 만료됐으면 false */
    public boolean isValidTicket(VerificationPurposeCode purpose, String emailHash, String ticket) {
        String saved = ticket == null ? null : redis.opsForValue().get(key(purpose, "ticket", emailHash));
        return saved != null && MessageDigest.isEqual(saved.getBytes(StandardCharsets.UTF_8), ticket.getBytes(StandardCharsets.UTF_8));
    }

    /** 다 쓴 확인증을 버린다 */
    public void removeTicket(VerificationPurposeCode purpose, String emailHash) {
        redis.delete(key(purpose, "ticket", emailHash));
    }

    /** 인증번호 유효 시간 (메일 안내용) */
    public long expireMinutes() {
        return Math.max(1, properties.expiration().toMinutes());
    }

    private long increment(String key, Duration ttl) {
        Long count = redis.opsForValue().increment(key);
        if (count != null && count == 1) {
            redis.expire(key, ttl);
        }
        return count == null ? 0 : count;
    }

    private static String key(VerificationPurposeCode purpose, String kind, String emailHash) {
        return KEY_PREFIX + purpose.getCode() + ":" + kind + ":" + emailHash;
    }
}
