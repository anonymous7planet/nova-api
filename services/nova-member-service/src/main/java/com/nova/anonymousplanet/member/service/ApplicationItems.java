package com.nova.anonymousplanet.member.service;

import java.util.LinkedHashSet;
import java.util.Set;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionSynchronization;
import com.nova.anonymousplanet.member.constant.ApplicationStageCode;
import com.nova.anonymousplanet.member.entity.MemberApplicationEntity;
import com.nova.anonymousplanet.member.repository.MemberApplicationRepository;
import com.nova.anonymousplanet.member.storage.FileStorage;
import com.nova.anonymousplanet.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.member.repository.UserHobbyRepository;
import com.nova.anonymousplanet.member.repository.UserIntroductionRepository;
import com.nova.anonymousplanet.member.repository.UserProfileImageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : ApplicationItems
 * author : Jinhong Min
 * date : 2027-01-01
 * description : 심사하는 회원 정보를 항목별 해시로 만들고, 이전과 달라진 항목을 찾는다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-01      Jinhong Min      최초 생성
 * ==============================================
 */
@lombok.extern.slf4j.Slf4j
@Component
@RequiredArgsConstructor
class ApplicationItems {

    private final UserProfileImageRepository imageRepository;
    private final UserHobbyRepository hobbyRepository;
    private final UserIntroductionRepository introductionRepository;
    private final MemberApplicationRepository applicationRepository;
    private final FileStorage fileStorage;

    /** 반려한 신청에 지금 사진을 남긴다. 같은 단계에서 전에 남긴 것은 푼다 */
    void keepPhotos(MemberApplicationEntity application) {
        releasePhotos(application.getUserId(), application.getStage());
        application.keepPhotos(imageRepository.findByUserIdOrderBySortOrderAsc(application.getUserId()).stream()
                .map(image -> image.getImageUrl()).toList());
    }

    /** 남긴 사진을 푼다. 더는 쓰지 않는 파일은 저장이 확정된 뒤에 지운다 */
    void releasePhotos(Long userId, ApplicationStageCode stage) {
        List<MemberApplicationEntity> kept = applicationRepository.findByUserIdAndPhotoKeysNotNull(userId);
        Set<String> unused = new LinkedHashSet<>();
        kept.stream().filter(a -> a.getStage() == stage).forEach(a -> {
            unused.addAll(a.keptPhotos());
            a.keepPhotos(null);
        });
        kept.forEach(a -> unused.removeAll(a.keptPhotos()));
        imageRepository.findByUserIdOrderBySortOrderAsc(userId).forEach(image -> unused.remove(image.getImageUrl()));
        if (!unused.isEmpty() && TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    unused.forEach(ApplicationItems.this::deleteQuietly);
                }
            });
        }
    }

    private void deleteQuietly(String key) {
        try {
            fileStorage.delete(key);
        } catch (RuntimeException e) {
            log.warn("프로필 사진 파일 삭제 실패 key={}", key, e);
        }
    }

    /** {@code NICKNAME=ab12..;PHOTO=..} 모양. 값은 남기지 않는다 */
    String hashes(UserProfileEntity p) {
        Long userId = p.getId();
        Map<String, Object> items = new LinkedHashMap<>();
        items.put("NICKNAME", p.getNickname());
        items.put("REGION", Arrays.asList(p.getCityHash(), p.getDistrict()));
        items.put("PHOTO", imageRepository.findByUserIdOrderBySortOrderAsc(userId).stream()
                .map(i -> i.getImageUrl() + "," + i.getIsMain() + "," + i.getIdPhoto()).toList());
        items.put("HOBBY", hobbyRepository.findByUserIdOrderByIdAsc(userId).stream().map(h -> String.valueOf(h.getHobby())).sorted().toList());
        items.put("INTRODUCTION", introductionRepository.findByUserIdOrderByIdAsc(userId).stream()
                .map(i -> Arrays.asList(i.getTitle(), i.getContent())).toList());
        items.put("HEIGHT", p.getHeight() == null ? null : p.getHeight().setScale(2, java.math.RoundingMode.HALF_UP));
        items.put("BODY_TYPE", p.getBodyType());
        items.put("MBTI", p.getMbti());
        items.put("BLOOD_TYPE", p.getBloodType());
        items.put("JOB", Arrays.asList(p.getJobCategory(), p.getJobDetail()));
        items.put("INCOME", p.getIncomeRange());
        items.put("EDUCATION", Arrays.asList(p.getEducationLevel(), p.getElementarySchool(), p.getMiddleSchool(), p.getHighSchool(), p.getUniversity(),
                p.getMajor(), p.getKindergarten(), p.getGraduateSchool(), p.getGraduateMajor()));
        items.put("COMPANY", p.getCompanyName());
        items.put("RELIGION", p.getReligion());
        items.put("SMOKING", Arrays.asList(p.getIsSmoker(), p.getSmokingAmount(), p.getSmokeType()));
        items.put("DRINKING", Arrays.asList(p.getIsDrinker(), p.getDrinkingAmount(), p.getDrinkingType()));
        items.put("FAMILY", Arrays.asList(p.getMaritalStatus(), p.getHasChildren(), p.getMarriagePlan(), p.getSiblingOrder()));
        return items.entrySet().stream().map(e -> e.getKey() + "=" + hash(Objects.toString(e.getValue()))).collect(Collectors.joining(";"));
    }

    /** 달라진 항목 이름. 비교할 이전 기록이 없으면 null. 한쪽에만 있는 항목은 세지 않는다 (나중에 항목을 늘려도 되게) */
    static List<String> changed(String before, String now) {
        if (before == null) {
            return null;
        }
        Map<String, String> old = parse(before);
        return parse(now).entrySet().stream().filter(e -> old.containsKey(e.getKey()) && !old.get(e.getKey()).equals(e.getValue()))
                .map(Map.Entry::getKey).toList();
    }

    private static Map<String, String> parse(String hashes) {
        return Arrays.stream(hashes.split(";")).map(item -> item.split("=", 2))
                .collect(Collectors.toMap(item -> item[0], item -> item[1], (a, b) -> a, LinkedHashMap::new));
    }

    private static String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)), 0, 8);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
