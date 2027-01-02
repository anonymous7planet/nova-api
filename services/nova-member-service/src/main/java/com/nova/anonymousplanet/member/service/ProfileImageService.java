package com.nova.anonymousplanet.member.service;

import java.util.stream.Collectors;
import java.util.Set;
import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import com.nova.anonymousplanet.security.permission.AdminPermissions;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.member.repository.MemberApplicationRepository;
import com.nova.anonymousplanet.member.exception.MemberErrorCode;
import com.nova.anonymousplanet.member.exception.token.NotFoundTokenException;
import com.nova.anonymousplanet.member.exception.user.InvalidProfileImageException;
import com.nova.anonymousplanet.member.exception.user.ProfileImageCountException;
import com.nova.anonymousplanet.member.exception.user.ProfileImageNotFoundException;
import com.nova.anonymousplanet.member.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.member.dto.v1.ProfileImageDto;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.member.entity.UserProfileImageEntity;
import com.nova.anonymousplanet.member.image.ProfileImageProcessor;
import com.nova.anonymousplanet.member.repository.UserProfileImageRepository;
import com.nova.anonymousplanet.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.member.storage.FileStorage;
import com.nova.anonymousplanet.core.exception.category.BadRequestException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : ProfileImageService
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 프로필 사진 전체 교체·목록·보기 (예시 도메인). 사진은 3~5장, 압축해 파일 저장소에 두고 DB에는 저장 키를 남긴다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProfileImageService {

    public static final int MIN_COUNT = 3;
    /** 소개팅/맞선을 켠 회원의 최소 장수 */
    public static final int DATING_MIN_COUNT = 3;
    public static final int MAX_COUNT = 5;

    /** 저장 파일 이름: UUID.jpg (사용자가 보낸 이름은 쓰지 않는다) */
    private static final Pattern FILE_NAME = Pattern.compile("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.jpg$");

    private final UserProfileRepository userProfileRepository;
    private final UserProfileImageRepository imageRepository;
    private final ProfileImageProcessor imageProcessor;
    private final FileStorage fileStorage;
    private final MemberApplicationRepository applicationRepository;

    /**
     * 사진 전체 교체. 보낸 순서가 노출 순서이고 첫 장이 대표 사진이다.
     * 1. 개수(3~5장)와 증명사진 확인, 모든 사진을 검사·압축 (하나라도 잘못되면 아무것도 바꾸지 않는다)
     * 2. 새 파일 저장 → DB 교체
     * 3. 저장이 확정되면 예전 파일을, 실패하면 새 파일을 지운다
     */
    @Transactional
    public List<ProfileImageDto.ImageResponse> replace(Long userId, List<MultipartFile> files, Integer idPhotoOrder) {
        requireLogin(userId);
        UserProfileEntity profile = userProfileRepository.findById(userId).orElseThrow(UserNotFoundException::new);
        boolean dating = profile.isDatingEnabled();
        if (files == null || files.size() < MIN_COUNT || files.size() > MAX_COUNT) {
            throw new ProfileImageCountException();
        }
        if (idPhotoOrder == null ? dating : idPhotoOrder < 1 || idPhotoOrder > files.size()) {
            throw new BadRequestException(MemberErrorCode.ID_PHOTO_REQUIRED);
        }
        List<byte[]> jpegs = files.stream().map(this::compress).toList();

        List<String> newKeys = new ArrayList<>();
        try {
            for (byte[] jpeg : jpegs) {
                String key = profile.getUserUuid() + "/" + UUID.randomUUID() + ".jpg";
                fileStorage.save(key, jpeg);
                newKeys.add(key);
            }
        } catch (RuntimeException e) {
            newKeys.forEach(this::deleteQuietly);
            throw e;
        }

        List<UserProfileImageEntity> old = imageRepository.findByUserIdOrderBySortOrderAsc(userId);
        // 반려 때의 사진은 다시 심사할 때 비교하므로 파일을 남긴다
        Set<String> kept = applicationRepository.findByUserIdAndPhotoKeysNotNull(userId).stream()
                .flatMap(application -> application.keptPhotos().stream()).collect(Collectors.toSet());
        List<String> oldKeys = old.stream().map(UserProfileImageEntity::getImageUrl).filter(key -> !kept.contains(key)).toList();
        boolean inTransaction = registerCleanup(oldKeys, newKeys);
        List<UserProfileImageEntity> saved;
        try {
            imageRepository.deleteAll(old);
            List<UserProfileImageEntity> images = new ArrayList<>();
            for (int i = 0; i < newKeys.size(); i++) {
                images.add(UserProfileImageEntity.create(userId, newKeys.get(i), i + 1, idPhotoOrder != null && idPhotoOrder == i + 1));
            }
            saved = imageRepository.saveAll(images);
        } catch (RuntimeException e) {
            if (!inTransaction) {
                newKeys.forEach(this::deleteQuietly);
            }
            throw e;
        }
        if (!inTransaction) {
            oldKeys.forEach(this::deleteQuietly);
        }
        return saved.stream().map(ProfileImageDto.ImageResponse::from).toList();
    }

    /** 이미 올린 사진 중 한 장을 증명사진으로 정한다. 전에 정한 사진은 풀린다 */
    @Transactional(isolation = Isolation.READ_COMMITTED) // 잠금을 기다린 뒤, 앞에서 정한 증명사진까지 보고 풀어야 한 장만 남는다
    public List<ProfileImageDto.ImageResponse> chooseIdPhoto(Long userId, Long imageId) {
        requireLogin(userId);
        userProfileRepository.findForUpdate(userId).orElseThrow(UserNotFoundException::new); // 한 번에 하나씩
        List<UserProfileImageEntity> images = imageRepository.findByUserIdOrderBySortOrderAsc(userId);
        if (images.stream().noneMatch(image -> image.getId().equals(imageId))) {
            throw new ProfileImageNotFoundException();
        }
        images.forEach(image -> image.changeIdPhoto(image.getId().equals(imageId)));
        return images.stream().map(ProfileImageDto.ImageResponse::from).toList();
    }

    /** 내 사진 목록 (노출 순서대로) */
    @Transactional(readOnly = true)
    public List<ProfileImageDto.ImageResponse> list(Long userId) {
        requireLogin(userId);
        return imageRepository.findByUserIdOrderBySortOrderAsc(userId).stream()
                .map(ProfileImageDto.ImageResponse::from).toList();
    }

    /**
     * 사진 파일 (JPEG). 지금 쓰고 있는 사진만 준다.
     * 파일 이름은 서버가 만든 형식(UUID.jpg)만 받아 다른 경로(../ 등)로 나가지 못하게 한다.
     */
    @Transactional(readOnly = true)
    public byte[] load(String userUuid, String fileName) {
        if (userUuid == null || fileName == null || !FILE_NAME.matcher(fileName).matches() || userUuid.contains("/") || userUuid.contains("..")) {
            throw new ProfileImageNotFoundException();
        }
        String key = userUuid + "/" + fileName;
        if (!imageRepository.existsByImageUrl(key)) {
            throw new ProfileImageNotFoundException();
        }
        return fileStorage.load(key).orElseThrow(ProfileImageNotFoundException::new);
    }

    /** 지난 반려 때의 사진. 심사용이라 관리자만 부른다. 남겨 둔 파일만 준다 */
    @Transactional(readOnly = true)
    public byte[] loadPrevious(UserInfo operator, String userUuid, String fileName) {
        UserProfileEntity profile = userProfileRepository.findByUserUuid(userUuid).orElseThrow(UserNotFoundException::new);
        if (profile.getUsedServiceMode() == ServiceModeCode.MATCH) {
            AdminPermissions.requireAdmin(operator);
        }
        String key = userUuid + "/" + fileName;
        if (!FILE_NAME.matcher(fileName).matches() || applicationRepository.findByUserIdAndPhotoKeysNotNull(profile.getId()).stream()
                .noneMatch(application -> application.keptPhotos().contains(key))) {
            throw new ProfileImageNotFoundException();
        }
        return fileStorage.load(key).orElseThrow(ProfileImageNotFoundException::new);
    }

    private static void requireLogin(Long userId) {
        if (userId == null) {
            throw new NotFoundTokenException(); // 게이트웨이를 거치지 않았거나 로그인 정보가 없다
        }
    }

    private byte[] compress(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidProfileImageException();
        }
        try {
            return imageProcessor.toJpeg(file.getBytes());
        } catch (IOException e) {
            throw new InvalidProfileImageException();
        }
    }

    /**
     * 트랜잭션이 끝난 뒤 파일 정리를 예약한다. 확정되면 예전 파일, 취소되면 새 파일을 지운다.
     * 트랜잭션 밖(단위 테스트 등)이면 예약하지 않고 false 를 돌려준다. 그때는 부르는 쪽이 바로 정리한다.
     */
    private boolean registerCleanup(List<String> oldKeys, List<String> newKeys) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return false;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                (status == STATUS_COMMITTED ? oldKeys : newKeys).forEach(ProfileImageService.this::deleteQuietly);
            }
        });
        return true;
    }

    /** 파일 삭제 실패는 기록만 한다 (남은 파일은 DB에 없어 보이지 않는다) */
    private void deleteQuietly(String key) {
        try {
            fileStorage.delete(key);
        } catch (RuntimeException e) {
            log.warn("프로필 사진 파일 삭제 실패 key={}", key, e);
        }
    }
}
