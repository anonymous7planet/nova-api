package com.nova.anonymousplanet.auth.member.entity;

import com.nova.anonymousplanet.persistence.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.entity
 * fileName : InquiryFileEntity
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 문의 첨부 파일
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Entity
@Table(name = "tb_inquiry_file", indexes = @Index(name = "idx_inquiry_file_inquiry", columnList = "inquiry_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class InquiryFileEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "file_id")
    private Long id;

    @Column(name = "inquiry_id", nullable = false, updatable = false, comment = "문의 번호")
    private Long inquiryId;

    @Column(name = "storage_key", nullable = false, updatable = false, length = 100, comment = "저장 위치 (서버가 만든 이름)")
    private String storageKey;

    @Column(name = "original_name", nullable = false, updatable = false, length = 200, comment = "회원이 올린 파일 이름")
    private String originalName;

    @Column(name = "content_type", nullable = false, updatable = false, length = 50, comment = "파일 형식. 화면에 보여 줄 수 있는 이미지만 image/* 이다")
    private String contentType;

    @Column(name = "file_size", nullable = false, updatable = false, comment = "파일 크기 (바이트)")
    private Long fileSize;

    public static InquiryFileEntity create(Long inquiryId, String storageKey, String originalName, String contentType, long fileSize) {
        InquiryFileEntity file = new InquiryFileEntity();
        file.inquiryId = inquiryId;
        file.storageKey = storageKey;
        file.originalName = originalName;
        file.contentType = contentType;
        file.fileSize = fileSize;
        return file;
    }

    public boolean isImage() {
        return contentType.startsWith("image/");
    }
}
