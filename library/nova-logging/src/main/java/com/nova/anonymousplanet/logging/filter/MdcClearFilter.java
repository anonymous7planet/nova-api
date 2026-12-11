package com.nova.anonymousplanet.logging.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.logging.filter
 * fileName : MdcClearFilter
 * author : Jinhong Min
 * date : 2025-12-08
 * description :
 * 요청 전체를 가장 바깥에서 감싸는 MDC 정리 필터 (FilterOrder.MDC_CLEAR_FILTER)
 * - 시작할 때 비운다: 스레드에 이전 값이 남아 있어도 이번 요청 값만 쓰도록
 * - 끝날 때 비운다: 다른 필터가 요청 처리 뒤에 남기는 로그까지 MDC가 붙은 다음에 정리
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-12-08      Jinhong Min      최초 생성
 * 2026-12-11      Jinhong Min      가장 바깥으로 이동, 시작할 때도 비우기
 * ==============================================
 */

@Slf4j
public class MdcClearFilter extends OncePerRequestFilter {
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        MDC.clear();
        try {
            filterChain.doFilter(request, response);
        }finally {
            MDC.clear();
        }
    }
}
