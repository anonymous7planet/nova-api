package com.nova.anonymousplanet.client.retry;

import feign.Request.HttpMethod;
import feign.DefaultRetryer;
import feign.RetryableException;
import feign.Retryer;

import java.util.EnumSet;
import java.util.Set;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.client.retry
 * fileName : IdempotentOnlyRetryer
 * author : Jinhong Min
 * date : 2026-12-10
 * description :
 * 여러 번 실행해도 결과가 같은 조회 요청(GET·HEAD·OPTIONS)만 재시도하는 Feign Retryer
 * - POST·PUT·PATCH·DELETE는 재시도하지 않고 바로 실패시킨다.
 *   (상대 서비스가 이미 처리했는데 응답만 늦은 경우, 재시도하면 저장·변경이 중복 실행될 수 있음)
 * - 재시도 간격은 period에서 시작해 1.5배씩 늘어나며 maxPeriod를 넘지 않는다. (feign.DefaultRetryer)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-10      Jinhong Min      최초 생성
 * ==============================================
 */
public class IdempotentOnlyRetryer implements Retryer {

    private static final Set<HttpMethod> RETRYABLE_METHODS = EnumSet.of(HttpMethod.GET, HttpMethod.HEAD, HttpMethod.OPTIONS);

    private final long period;
    private final long maxPeriod;
    private final int maxAttempts;
    private final Retryer delegate;

    /**
     * @param period      첫 재시도 대기 시간(ms)
     * @param maxPeriod   최대 재시도 대기 시간(ms)
     * @param maxAttempts 첫 시도를 포함한 총 시도 횟수
     */
    public IdempotentOnlyRetryer(long period, long maxPeriod, int maxAttempts) {
        this.period = period;
        this.maxPeriod = maxPeriod;
        this.maxAttempts = maxAttempts;
        this.delegate = new DefaultRetryer(period, maxPeriod, maxAttempts);
    }

    @Override
    public void continueOrPropagate(RetryableException e) {
        if (!isRetryable(e.method())) {
            throw e;
        }
        delegate.continueOrPropagate(e);
    }

    /**
     * Feign은 요청마다 clone()으로 새 Retryer를 만든다. 시도 횟수가 요청끼리 섞이지 않도록 새 인스턴스를 돌려준다.
     */
    @Override
    public Retryer clone() {
        return new IdempotentOnlyRetryer(period, maxPeriod, maxAttempts);
    }

    private boolean isRetryable(HttpMethod method) {
        return method != null && RETRYABLE_METHODS.contains(method);
    }
}
