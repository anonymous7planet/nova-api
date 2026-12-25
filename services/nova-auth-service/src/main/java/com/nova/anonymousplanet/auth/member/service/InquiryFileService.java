package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.member.dto.v1.InquiryDto;
import com.nova.anonymousplanet.auth.member.dto.v1.ReportDto;
import com.nova.anonymousplanet.auth.member.entity.InquiryFileEntity;
import com.nova.anonymousplanet.auth.member.repository.InquiryFileRepository;
import com.nova.anonymousplanet.auth.storage.FileStorage;
import com.nova.anonymousplanet.core.exception.category.BadRequestException;
import com.nova.anonymousplanet.core.exception.category.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : InquiryFileService
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 문의 첨부 파일. 받는 형식은 신고 증거 파일과 같다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
public class InquiryFileService {

    static final int MAX_COUNT = 3;

    private final InquiryFileRepository fileRepository;
    private final FileStorage fileStorage;

    /** 개수(3개까지, 없어도 된다)와 형식을 확인한다. 하나라도 잘못되면 400 */
    public List<UserReportFileService.CheckedFile> check(List<MultipartFile> files) {
        if (files == null) {
            return List.of();
        }
        if (files.size() > MAX_COUNT) {
            throw new BadRequestException(AuthErrorCode.INQUIRY_FILE_COUNT);
        }
        return files.stream().map(UserReportFileService::checkOne).toList();
    }

    /** 부르는 쪽의 트랜잭션에 참여한다. 문의 저장이 취소되면 저장한 파일도 지운다 */
    @Transactional
    public void save(Long inquiryId, List<UserReportFileService.CheckedFile> files) {
        List<String> keys = new ArrayList<>();
        UserReportFileService.deleteOnRollback(fileStorage, keys);
        for (UserReportFileService.CheckedFile file : files) {
            String key = "inquiries/" + inquiryId + "/" + UUID.randomUUID() + "." + file.extension();
            keys.add(key);
            fileStorage.save(key, file.content());
            fileRepository.save(InquiryFileEntity.create(inquiryId, key, file.name(), file.contentType(), file.content().length));
        }
    }

    /** @param admin 관리자 화면에 줄 주소인지 */
    @Transactional(readOnly = true)
    public List<InquiryDto.FileResponse> getFiles(Long inquiryId, boolean admin) {
        return fileRepository.findByInquiryIdOrderByIdAsc(inquiryId).stream().map(file -> InquiryDto.FileResponse.from(file, admin)).toList();
    }

    /** 파일 내용. 다른 문의의 파일 번호이거나 없으면 404 */
    @Transactional(readOnly = true)
    public ReportDto.FileContent load(Long inquiryId, Long fileId) {
        InquiryFileEntity file = fileRepository.findByIdAndInquiryId(fileId, inquiryId).orElseThrow(() -> notFound(fileId));
        return new ReportDto.FileContent(file.getOriginalName(), file.getContentType(),
                fileStorage.load(file.getStorageKey()).orElseThrow(() -> notFound(fileId)));
    }

    private static RuntimeException notFound(Long fileId) {
        return new NotFoundException(AuthErrorCode.REPORT_FILE_NOT_FOUND).messageArgs(fileId);
    }
}
