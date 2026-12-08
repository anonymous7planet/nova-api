package com.nova.anonymousplanet.core.model.response;

import java.io.Serializable;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.core.model.response
 * fileName : NovaPagingResponse
 * author : Jinhong Min
 * date : 2026-02-27
 * description :
 * 오프셋(페이지 번호) 기반 페이징 응답 데이터
 * - NovaResponse의 data에 담아서 사용한다: NovaResponse<NovaPagingResponse<T>>
 * - page는 0부터 시작한다 (Spring Data Pageable 기준과 동일)
 * - totalPages, hasNext, hasPrevious는 직접 받지 않고 내부에서 계산하여 값 불일치를 막는다
 * - Spring Data Page 변환은 nova-persistence의 NovaPagingUtils를 사용한다 (nova-core는 spring-data 비의존)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-02-27      Jinhong Min      최초 생성
 * 2026-12-08      Jinhong Min      전면 재작성 (계산 필드 자동화, map/empty 팩토리 추가)
 * ==============================================
 */
public record NovaPagingResponse<T>(
        List<T> content,        // 현재 페이지 데이터 (없으면 빈 리스트, null 아님)
        int page,               // 현재 페이지 번호 (0부터 시작)
        int size,               // 요청한 페이지 크기
        int numberOfElements,   // 현재 페이지의 실제 데이터 수 (마지막 페이지에서는 size보다 작을 수 있음)
        long totalElements,     // 전체 데이터 수
        int totalPages,         // 전체 페이지 수
        boolean first,          // 첫 페이지 여부
        boolean last,           // 마지막 페이지 여부
        boolean hasNext,        // 다음 페이지 존재 여부
        boolean hasPrevious     // 이전 페이지 존재 여부
) implements Serializable {

    /**
     * Compact Constructor: content를 null이 아닌 불변 리스트로 정규화
     * (역직렬화 시에도 실행되므로 값 보정만 하고 계산은 하지 않는다)
     */
    public NovaPagingResponse {
        content = (content == null) ? List.of() : Collections.unmodifiableList(content);
    }

    /**
     * 페이징 응답 생성 (계산 필드는 내부에서 산출)
     *
     * @param content       현재 페이지 데이터
     * @param page          현재 페이지 번호 (0부터)
     * @param size          페이지 크기 (1 이상)
     * @param totalElements 전체 데이터 수 (0 이상)
     */
    public static <T> NovaPagingResponse<T> of(List<T> content, int page, int size, long totalElements) {
        if (page < 0) {
            throw new IllegalArgumentException("page는 0 이상이어야 합니다: " + page);
        }
        if (size < 1) {
            throw new IllegalArgumentException("size는 1 이상이어야 합니다: " + size);
        }
        if (totalElements < 0) {
            throw new IllegalArgumentException("totalElements는 0 이상이어야 합니다: " + totalElements);
        }

        List<T> safeContent = (content == null) ? List.of() : content;
        int totalPages = (int) ((totalElements + size - 1) / size);
        boolean hasNext = page + 1 < totalPages;
        boolean hasPrevious = page > 0;

        return new NovaPagingResponse<>(
                safeContent,
                page,
                size,
                safeContent.size(),
                totalElements,
                totalPages,
                !hasPrevious,
                !hasNext,
                hasNext,
                hasPrevious
        );
    }

    /**
     * 데이터가 없는 빈 페이지 응답
     */
    public static <T> NovaPagingResponse<T> empty(int page, int size) {
        return of(List.of(), page, size, 0);
    }

    /**
     * content 타입 변환 (예: Entity -> 응답 DTO), 페이징 정보는 그대로 유지
     */
    public <R> NovaPagingResponse<R> map(Function<? super T, ? extends R> mapper) {
        Objects.requireNonNull(mapper, "mapper must not be null");
        List<R> mapped = content.stream().<R>map(mapper).toList();
        return new NovaPagingResponse<>(
                mapped, page, size, numberOfElements, totalElements, totalPages, first, last, hasNext, hasPrevious
        );
    }
}
