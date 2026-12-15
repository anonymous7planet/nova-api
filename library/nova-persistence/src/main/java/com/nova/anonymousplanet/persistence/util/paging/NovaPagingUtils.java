package com.nova.anonymousplanet.persistence.util.paging;

import com.nova.anonymousplanet.core.model.response.NovaPagingResponse;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.support.PageableExecutionUtils;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.LongSupplier;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.persistence.util.paging
 * fileName : NovaPagingUtils
 * author : Jinhong Min
 * date : 2026-12-08
 * description :
 * Spring Data Page / QueryDSL 조회 결과를 NovaPagingResponse로 변환하는 유틸리티
 * - nova-core는 spring-data에 의존하지 않으므로 변환 로직은 이 모듈에 둔다
 * - 현재 사용하는 곳은 없다. 나중에 필요할 때 쓰도록 남겨 둔다.
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-08      Jinhong Min      최초 생성
 * ==============================================
 */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class NovaPagingUtils {

    /**
     * Spring Data Page -> NovaPagingResponse
     */
    public static <T> NovaPagingResponse<T> from(Page<T> page) {
        Objects.requireNonNull(page, "page must not be null");
        if (page.getPageable().isUnpaged()) {
            // 페이징 없이 전체 조회한 경우: 전체를 한 페이지로 취급
            int size = Math.max(page.getNumberOfElements(), 1);
            return NovaPagingResponse.of(page.getContent(), 0, size, page.getTotalElements());
        }
        return NovaPagingResponse.of(page.getContent(), page.getNumber(), page.getSize(), page.getTotalElements());
    }

    /**
     * Spring Data Page -> NovaPagingResponse (content 타입 변환 포함, 예: Entity -> DTO)
     */
    public static <E, R> NovaPagingResponse<R> from(Page<E> page, Function<? super E, ? extends R> mapper) {
        return from(page).map(mapper);
    }

    /**
     * QueryDSL 조회 결과 -> NovaPagingResponse
     * count 쿼리는 필요한 경우에만 실행된다 (첫 페이지에서 content가 size보다 적거나, 마지막 페이지인 경우 생략)
     *
     * @param content      현재 페이지 데이터 (offset/limit 적용된 조회 결과)
     * @param pageable     요청 페이징 정보
     * @param countQuery   전체 건수 조회 (예: () -> query.select(entity.count()).from(entity).fetchOne())
     */
    public static <T> NovaPagingResponse<T> of(List<T> content, Pageable pageable, LongSupplier countQuery) {
        return from(PageableExecutionUtils.getPage(content, pageable, countQuery));
    }
}
