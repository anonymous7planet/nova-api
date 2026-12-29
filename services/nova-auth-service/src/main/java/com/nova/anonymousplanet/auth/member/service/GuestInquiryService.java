package com.nova.anonymousplanet.auth.member.service;

import java.util.List;
import com.nova.anonymousplanet.client.account.AccountInternalClient;
import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.member.constant.InquiryStatusCode;
import com.nova.anonymousplanet.auth.member.dto.v1.GuestInquiryDto;
import com.nova.anonymousplanet.auth.member.entity.GuestInquiryEntity;
import com.nova.anonymousplanet.auth.member.repository.GuestInquiryRepository;
import com.nova.anonymousplanet.core.exception.category.ConflictException;
import com.nova.anonymousplanet.core.exception.category.NotFoundException;
import com.nova.anonymousplanet.core.model.response.NovaPagingResponse;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import com.nova.anonymousplanet.persistence.util.paging.NovaPagingUtils;
import com.nova.anonymousplanet.security.context.UserInfo;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : GuestInquiryService
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 비회원 1:1 문의. 답변은 메일로 보내지 않고, 문의한 사람이 접수 번호와 조회 비밀번호로 확인한다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
public class GuestInquiryService {

    /** 헷갈리는 글자(0·O, 1·I)를 뺀 32자. 12자리면 추측할 수 없다 (2의 60제곱 가지) */
    private static final String NO_CHARS = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final int NO_LENGTH = 12;

    private final GuestInquiryRepository guestInquiryRepository;
    private final GuestInquiryLimiter limiter;
    private final AccountInternalClient accountClient;
    private final EncryptionProvider encryptionProvider;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();

    // ---------- 비회원용 ----------

    @Transactional
    public GuestInquiryDto.CreateResponse create(String clientIp, GuestInquiryDto.CreateRequest request) {
        limiter.checkDaily(clientIp);
        GuestInquiryEntity inquiry = guestInquiryRepository.save(GuestInquiryEntity.builder()
                .inquiryNo(newInquiryNo())
                .category(request.category())
                .name(encryptionProvider.encrypt(request.name()))
                .email(encryptionProvider.encrypt(request.email()))
                .title(encryptionProvider.encrypt(request.title()))
                .content(encryptionProvider.encrypt(request.content()))
                .password(passwordEncoder.encode(request.password()))
                .inquiredAt(LocalDateTime.now(clock))
                .build());
        return new GuestInquiryDto.CreateResponse(inquiry.getInquiryNo(), inquiry.getInquiredAt());
    }

    /** 번호가 없는지 비밀번호가 틀렸는지 구분하지 않고 404 (AUTH-404-11) */
    @Transactional(readOnly = true)
    public GuestInquiryDto.LookupResponse lookup(GuestInquiryDto.LookupRequest request) {
        String inquiryNo = normalize(request.inquiryNo());
        limiter.checkLookup(inquiryNo);
        GuestInquiryEntity inquiry = guestInquiryRepository.findByInquiryNo(inquiryNo)
                .filter(found -> passwordEncoder.matches(request.password(), found.getPassword()))
                .orElseThrow(() -> new NotFoundException(AuthErrorCode.GUEST_INQUIRY_MISMATCH));
        limiter.resetLookup(inquiryNo);
        return new GuestInquiryDto.LookupResponse(inquiry.getCategory(), encryptionProvider.decrypt(inquiry.getTitle()),
                encryptionProvider.decrypt(inquiry.getContent()), inquiry.getStatus(), inquiry.getInquiredAt(),
                encryptionProvider.decrypt(inquiry.getAnswer()), inquiry.getAnsweredAt());
    }

    // ---------- 관리자용 ----------

    @Transactional(readOnly = true)
    public NovaPagingResponse<GuestInquiryDto.AdminSummary> getInquiries(GuestInquiryDto.SearchRequest request) {
        return NovaPagingUtils.from(guestInquiryRepository.search(
                request.status() == null ? null : request.status() == InquiryStatusCode.ANSWERED,
                request.category(),
                request.from() == null ? null : request.from().atStartOfDay(),
                request.to() == null ? null : request.to().plusDays(1).atStartOfDay(), // 끝 날짜도 포함
                PageRequest.of(request.page(), request.size())),
                inquiry -> new GuestInquiryDto.AdminSummary(inquiry.getId(), inquiry.getInquiryNo(), inquiry.getCategory(),
                        encryptionProvider.decrypt(inquiry.getTitle()), encryptionProvider.decrypt(inquiry.getName()),
                        inquiry.getStatus(), inquiry.getInquiredAt(), inquiry.getAnsweredAt(), isOverdue(inquiry)));
    }

    @Transactional(readOnly = true)
    public GuestInquiryDto.AdminDetail getInquiry(Long inquiryId) {
        return toDetail(guestInquiryRepository.findById(inquiryId).orElseThrow(() -> notFound(inquiryId)));
    }

    /** 한 번만 할 수 있고 고칠 수 없다 */
    @Transactional
    public GuestInquiryDto.AdminDetail answer(UserInfo operator, Long inquiryId, String answer) {
        GuestInquiryEntity inquiry = guestInquiryRepository.findForAnswer(inquiryId).orElseThrow(() -> notFound(inquiryId));
        if (inquiry.getStatus() == InquiryStatusCode.ANSWERED) {
            throw new ConflictException(AuthErrorCode.INQUIRY_ALREADY_ANSWERED);
        }
        inquiry.answer(encryptionProvider.encrypt(answer.trim()), operator.userId(), LocalDateTime.now(clock));
        return toDetail(inquiry);
    }

    private GuestInquiryDto.AdminDetail toDetail(GuestInquiryEntity inquiry) {
        return new GuestInquiryDto.AdminDetail(inquiry.getId(), inquiry.getInquiryNo(), inquiry.getCategory(),
                encryptionProvider.decrypt(inquiry.getTitle()), encryptionProvider.decrypt(inquiry.getName()),
                inquiry.getStatus(), inquiry.getInquiredAt(), inquiry.getAnsweredAt(), isOverdue(inquiry),
                encryptionProvider.decrypt(inquiry.getEmail()), encryptionProvider.decrypt(inquiry.getContent()),
                encryptionProvider.decrypt(inquiry.getAnswer()), loginId(inquiry.getAnsweredBy()));
    }

    private boolean isOverdue(GuestInquiryEntity inquiry) {
        return inquiry.getStatus() == InquiryStatusCode.RECEIVED
                && !inquiry.getInquiredAt().isAfter(LocalDateTime.now(clock).minusHours(InquiryService.OVERDUE_HOURS));
    }

    private String newInquiryNo() {
        StringBuilder chars = new StringBuilder(NO_LENGTH);
        for (int i = 0; i < NO_LENGTH; i++) {
            chars.append(NO_CHARS.charAt(secureRandom.nextInt(NO_CHARS.length())));
        }
        return hyphenate(chars.toString());
    }

    /** 손으로 옮겨 적은 번호도 찾도록 글자와 숫자만 남기고 대문자로 바꾼다 */
    private static String normalize(String inquiryNo) {
        String chars = inquiryNo.replaceAll("[^0-9A-Za-z]", "").toUpperCase(Locale.ROOT);
        return chars.length() == NO_LENGTH ? hyphenate(chars) : chars;
    }

    private static String hyphenate(String chars) {
        return chars.substring(0, 4) + "-" + chars.substring(4, 8) + "-" + chars.substring(8);
    }

    private static RuntimeException notFound(Long inquiryId) {
        return new NotFoundException(AuthErrorCode.INQUIRY_NOT_FOUND).messageArgs(inquiryId);
    }

    /** 번호가 null 이거나 아이디가 없으면 null */
    private String loginId(Long userId) {
        return userId == null ? null : accountClient.getLoginIds(List.of(userId)).names().get(userId);
    }
}
