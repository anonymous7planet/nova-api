package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.member.dto.v1.ReportDto;
import com.nova.anonymousplanet.auth.member.entity.UserReportFileEntity;
import com.nova.anonymousplanet.auth.member.repository.UserReportFileRepository;
import com.nova.anonymousplanet.auth.storage.FileStorage;
import com.nova.anonymousplanet.core.exception.category.BadRequestException;
import com.nova.anonymousplanet.core.exception.category.NotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : UserReportFileService
 * author : Jinhong Min
 * date : 2026-12-24
 * description : 신고 첨부 파일 검사·저장·읽기. 증거이므로 줄이거나 바꾸지 않고 받은 그대로 저장한다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserReportFileService {

    static final int MAX_COUNT = 5;
    private static final int MAX_NAME_LENGTH = 200;
    /** 화면에 바로 보여 줄 수 있는 이미지. 실제 내용도 이미지여야 받는다 */
    private static final Set<String> IMAGES = Set.of("jpg", "jpeg", "png", "gif", "webp");
    /** 내려받기만 하는 파일. 실행 파일·HTML·압축 파일처럼 위험할 수 있는 것은 넣지 않는다 */
    private static final Set<String> DOWNLOAD_ONLY = Set.of("heic", "mp3", "m4a", "wav", "ogg", "aac", "amr", "3gp", "mp4", "mov", "webm", "pdf", "txt");

    private final UserReportFileRepository fileRepository;
    private final FileStorage fileStorage;

    /** 검사를 마친 파일 */
    public record CheckedFile(String name, String extension, String contentType, byte[] content) {
    }

    /** 개수(1~5개)와 형식을 확인한다. 하나라도 잘못되면 400 */
    public List<CheckedFile> check(List<MultipartFile> files) {
        if (files == null || files.isEmpty() || files.size() > MAX_COUNT) {
            throw new BadRequestException(AuthErrorCode.REPORT_FILE_COUNT);
        }
        return files.stream().map(UserReportFileService::checkOne).toList();
    }

    /** 부르는 쪽의 트랜잭션에 참여한다. 신고 저장이 취소되면 저장한 파일도 지운다 */
    @Transactional
    public void save(Long reportId, List<CheckedFile> files) {
        List<String> keys = new ArrayList<>();
        deleteOnRollback(fileStorage, keys);
        for (CheckedFile file : files) {
            String key = "reports/" + reportId + "/" + UUID.randomUUID() + "." + file.extension();
            keys.add(key);
            fileStorage.save(key, file.content());
            fileRepository.save(UserReportFileEntity.create(reportId, key, file.name(), file.contentType(), file.content().length));
        }
    }

    @Transactional(readOnly = true)
    public List<ReportDto.FileResponse> getFiles(Long reportId) {
        return fileRepository.findByReportIdOrderByIdAsc(reportId).stream().map(ReportDto.FileResponse::from).toList();
    }

    /** 파일 내용. 다른 신고의 파일 번호이거나 없으면 404 */
    @Transactional(readOnly = true)
    public ReportDto.FileContent load(Long reportId, Long fileId) {
        UserReportFileEntity file = fileRepository.findByIdAndReportId(fileId, reportId).orElseThrow(() -> notFound(fileId));
        return new ReportDto.FileContent(file.getOriginalName(), file.getContentType(),
                fileStorage.load(file.getStorageKey()).orElseThrow(() -> notFound(fileId)));
    }

    /** 지금 트랜잭션이 취소되면 그때까지 keys 에 담긴 파일을 지운다 */
    static void deleteOnRollback(FileStorage fileStorage, List<String> keys) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    keys.forEach(key -> deleteQuietly(fileStorage, key));
                }
            }
        });
    }

    /** 파일 하나의 형식을 확인한다. 문의 첨부 파일도 같은 규칙을 쓴다 */
    static CheckedFile checkOne(MultipartFile file) {
        String name = cleanName(file.getOriginalFilename());
        String extension = name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        byte[] content;
        try {
            content = file.getBytes();
        } catch (IOException e) {
            throw new BadRequestException(AuthErrorCode.REPORT_FILE_INVALID);
        }
        if (content.length == 0) {
            throw new BadRequestException(AuthErrorCode.REPORT_FILE_INVALID);
        }
        if (DOWNLOAD_ONLY.contains(extension)) {
            return new CheckedFile(name, extension, MediaType.APPLICATION_OCTET_STREAM_VALUE, content);
        }
        String imageType = imageType(content);
        if (!IMAGES.contains(extension) || imageType == null) {
            throw new BadRequestException(AuthErrorCode.REPORT_FILE_INVALID);
        }
        return new CheckedFile(name, extension, imageType, content);
    }

    /** 폴더 부분과 제어 문자를 빼고, 길면 확장자를 남기고 앞부분을 줄인다 */
    static String cleanName(String original) {
        String name = original == null ? "" : original.substring(Math.max(original.lastIndexOf('/'), original.lastIndexOf('\\')) + 1);
        name = name.replaceAll("[\\p{Cntrl}\\p{Cf}]", "").trim(); // 확장자를 속이는 글자 방향 문자(Cf)도 뺀다
        int dot = name.lastIndexOf('.');
        if (name.length() <= MAX_NAME_LENGTH || dot < 0 || name.length() - dot > 10) {
            return name.substring(0, Math.min(name.length(), MAX_NAME_LENGTH));
        }
        return name.substring(0, MAX_NAME_LENGTH - (name.length() - dot)) + name.substring(dot);
    }

    /** 파일 앞부분으로 알아낸 이미지 형식. 이미지가 아니면 null (확장자나 브라우저가 보낸 형식은 믿지 않는다) */
    private static String imageType(byte[] content) {
        String head = new String(content, 0, Math.min(content.length, 12), StandardCharsets.ISO_8859_1);
        if (head.startsWith("\u00FF\u00D8\u00FF")) {
            return MediaType.IMAGE_JPEG_VALUE;
        }
        if (head.startsWith("\u0089PNG\r\n")) {
            return MediaType.IMAGE_PNG_VALUE;
        }
        if (head.startsWith("GIF87a") || head.startsWith("GIF89a")) {
            return MediaType.IMAGE_GIF_VALUE;
        }
        return head.startsWith("RIFF") && head.startsWith("WEBP", 8) ? "image/webp" : null;
    }

    private static void deleteQuietly(FileStorage fileStorage, String key) {
        try {
            fileStorage.delete(key);
        } catch (RuntimeException e) {
            log.warn("첨부 파일 삭제 실패 key={}", key, e);
        }
    }

    private static RuntimeException notFound(Long fileId) {
        return new NotFoundException(AuthErrorCode.REPORT_FILE_NOT_FOUND).messageArgs(fileId);
    }
}
