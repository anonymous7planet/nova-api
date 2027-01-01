package com.nova.anonymousplanet.system.service;

import java.nio.charset.StandardCharsets;
import java.io.IOException;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.web.multipart.MultipartFile;
import com.nova.anonymousplanet.system.storage.DisplayImageStorage;
import com.nova.anonymousplanet.system.constant.DisplayContentTypeCode;
import com.nova.anonymousplanet.core.exception.category.BadRequestException;
import com.nova.anonymousplanet.core.exception.category.NotFoundException;
import com.nova.anonymousplanet.core.model.response.NovaPagingResponse;
import com.nova.anonymousplanet.persistence.util.paging.NovaPagingUtils;
import com.nova.anonymousplanet.security.activity.AdminActivityContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.security.permission.AdminPermissions;
import com.nova.anonymousplanet.system.constant.DisplayShapeCode;
import com.nova.anonymousplanet.system.dto.v1.AdminDisplayDto;
import com.nova.anonymousplanet.system.entity.DisplayEntity;
import com.nova.anonymousplanet.system.exception.SystemErrorCode;
import com.nova.anonymousplanet.system.repository.DisplayRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.stream.Stream;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.service
 * fileName : AdminDisplayService
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 팝업·배너 관리. 조회는 매니저 이상(NovaAdminAccessInterceptor), 바꾸는 것은 관리자 이상
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
public class AdminDisplayService {

    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "id");

    private final DisplayRepository displayRepository;
    private final Clock clock;
    private final DisplayImageStorage imageStorage;

    private static final long MAX_IMAGE_BYTES = 2L * 1024 * 1024;

    @Transactional(readOnly = true)
    public NovaPagingResponse<AdminDisplayDto.DisplayResponse> getDisplays(AdminDisplayDto.SearchQuery query, int page, int size) {
        LocalDateTime now = DisplayService.koreanNow(clock);
        return NovaPagingUtils.from(displayRepository.findAll(DisplayRepository.matches(query, now), PageRequest.of(page, size, NEWEST_FIRST)),
                display -> AdminDisplayDto.DisplayResponse.of(display, now));
    }

    @Transactional(readOnly = true)
    public AdminDisplayDto.DisplayResponse getDisplay(Long displayId) {
        return toResponse(find(displayId));
    }

    /** 꺼진 상태로 등록한다 */
    @Transactional
    public AdminDisplayDto.DisplayResponse create(UserInfo operator, AdminDisplayDto.SaveRequest request) {
        AdminPermissions.requireAdmin(operator);
        validate(request, request.contentType() == DisplayContentTypeCode.IMAGE);
        DisplayEntity display = displayRepository.save(DisplayEntity.create(request));
        AdminActivityContext.target(String.valueOf(display.getId()));
        AdminActivityContext.change("제목", null, display.getTitle());
        return toResponse(display);
    }

    @Transactional
    public AdminDisplayDto.DisplayResponse update(UserInfo operator, Long displayId, AdminDisplayDto.SaveRequest request) {
        AdminPermissions.requireAdmin(operator);
        DisplayEntity display = find(displayId);
        if (request.contentType() != null && request.contentType() != display.getContentType()) {
            throw new BadRequestException(SystemErrorCode.DISPLAY_TYPE_FIXED);
        }
        validate(request, display.isImageType());
        AdminActivityContext.change("노출할 사이트", display.getSite().getDesc(), request.site().getDesc());
        AdminActivityContext.change("모양", display.getShape().getDesc(), request.shape().getDesc());
        AdminActivityContext.change("볼 사람", display.getAudience().getDesc(), request.audience().getDesc());
        AdminActivityContext.change("제목", display.getTitle(), request.title());
        AdminActivityContext.change("링크", display.getLinkUrl(), request.linkUrl());
        AdminActivityContext.change("시작 일시", display.getStartAt().toString(), request.startAt().toString());
        AdminActivityContext.change("종료 일시", display.getEndAt().toString(), request.endAt().toString());
        AdminActivityContext.change("순서", display.getSortOrder().toString(), request.sortOrder().toString());
        display.update(request);
        return toResponse(display);
    }

    @Transactional
    public AdminDisplayDto.DisplayResponse changeVisibility(UserInfo operator, Long displayId, boolean visible) {
        AdminPermissions.requireAdmin(operator);
        DisplayEntity display = find(displayId);
        AdminActivityContext.change("상태", display.isVisible() ? "켜짐" : "꺼짐", visible ? "켜짐" : "꺼짐");
        if (visible && display.isImageType() && display.getImageKo() == null) {
            throw new BadRequestException(SystemErrorCode.DISPLAY_IMAGE_REQUIRED);
        }
        display.changeVisibility(visible);
        return toResponse(display);
    }

    @Transactional
    public AdminDisplayDto.DisplayResponse uploadImage(UserInfo operator, Long displayId, String lang, MultipartFile file) {
        AdminPermissions.requireAdmin(operator);
        DisplayEntity display = findImageType(displayId);
        byte[] content = read(file);
        String fileName = imageStorage.save(content, extension(content));
        afterRollback(() -> imageStorage.delete(fileName));
        String old = display.changeImage(lang, fileName);
        afterCommit(() -> imageStorage.delete(old));
        AdminActivityContext.change("이미지(" + lang + ")", old, fileName);
        return toResponse(display);
    }

    /** 한국어 이미지는 지우지 않고 새로 올려 바꾼다 */
    @Transactional
    public AdminDisplayDto.DisplayResponse deleteImage(UserInfo operator, Long displayId, String lang) {
        AdminPermissions.requireAdmin(operator);
        DisplayEntity display = findImageType(displayId);
        if (lang.equals("ko")) {
            throw new BadRequestException(SystemErrorCode.DISPLAY_IMAGE_REQUIRED);
        }
        String old = display.changeImage(lang, null);
        afterCommit(() -> imageStorage.delete(old));
        AdminActivityContext.change("이미지(" + lang + ")", old, null);
        return toResponse(display);
    }

    private DisplayEntity findImageType(Long displayId) {
        DisplayEntity display = find(displayId);
        if (!display.isImageType()) {
            throw new BadRequestException(SystemErrorCode.DISPLAY_NOT_IMAGE_TYPE);
        }
        return display;
    }

    private static byte[] read(MultipartFile file) {
        if (file.isEmpty() || file.getSize() > MAX_IMAGE_BYTES) {
            throw new BadRequestException(SystemErrorCode.DISPLAY_IMAGE_INVALID);
        }
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new BadRequestException(SystemErrorCode.DISPLAY_IMAGE_INVALID);
        }
    }

    /** 파일 앞부분으로 형식을 정한다. 확장자나 브라우저가 보낸 형식은 믿지 않는다 */
    private static String extension(byte[] content) {
        String head = new String(content, 0, Math.min(content.length, 8), StandardCharsets.ISO_8859_1);
        if (head.startsWith("\u00FF\u00D8\u00FF")) {
            return "jpg";
        }
        if (head.startsWith("\u0089PNG\r\n")) {
            return "png";
        }
        throw new BadRequestException(SystemErrorCode.DISPLAY_IMAGE_INVALID);
    }

    private static void afterCommit(Runnable task) {
        synchronize(TransactionSynchronization.STATUS_COMMITTED, task);
    }

    private static void afterRollback(Runnable task) {
        synchronize(TransactionSynchronization.STATUS_ROLLED_BACK, task);
    }

    private static void synchronize(int when, Runnable task) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            if (when == TransactionSynchronization.STATUS_COMMITTED) {
                task.run(); // 트랜잭션 밖(단위 테스트)
            }
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == when) {
                    task.run();
                }
            }
        });
    }

    /** 여러 값을 함께 봐야 아는 규칙 */
    private static void validate(AdminDisplayDto.SaveRequest request, boolean image) {
        if (!request.startAt().isBefore(request.endAt())) {
            throw new BadRequestException(SystemErrorCode.INVALID_DISPLAY_PERIOD).messageArgs(request.startAt(), request.endAt());
        }
        if (image) {
            return; // 본문·버튼은 저장하지 않고, 이미지는 켤 때 확인한다
        }
        if (request.shape() != DisplayShapeCode.TOP_BANNER && (request.content() == null || request.contentEn() == null)) {
            throw new BadRequestException(SystemErrorCode.DISPLAY_CONTENT_REQUIRED).messageArgs(request.shape());
        }
        boolean anyButton = Stream.of(request.buttonText(), request.buttonTextEn(), request.buttonTextJa(), request.buttonTextZh(), request.linkUrl())
                .anyMatch(value -> value != null);
        if (anyButton && (request.buttonText() == null || request.buttonTextEn() == null || request.linkUrl() == null)) {
            throw new BadRequestException(SystemErrorCode.DISPLAY_BUTTON_INCOMPLETE);
        }
    }

    private DisplayEntity find(Long displayId) {
        return displayRepository.findById(displayId)
                .orElseThrow(() -> new NotFoundException(SystemErrorCode.DISPLAY_NOT_FOUND).messageArgs(displayId));
    }

    private AdminDisplayDto.DisplayResponse toResponse(DisplayEntity display) {
        return AdminDisplayDto.DisplayResponse.of(display, DisplayService.koreanNow(clock));
    }
}
