package com.nova.anonymousplanet.member.service;

import com.nova.anonymousplanet.member.constant.ApplicationStageCode;
import com.nova.anonymousplanet.member.storage.FileStorage;
import com.nova.anonymousplanet.member.entity.MemberApplicationEntity;
import com.nova.anonymousplanet.member.entity.UserProfileImageEntity;
import com.nova.anonymousplanet.member.repository.MemberApplicationRepository;
import com.nova.anonymousplanet.member.repository.UserProfileImageRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.service
 * fileName : ApplicationItemsPhotoTest
 * author : Jinhong Min
 * date : 2027-01-02
 * description : 반려 때의 사진을 남기고 지우기
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2027-01-02      Jinhong Min      최초 생성
 * ==============================================
 */
class ApplicationItemsPhotoTest {

    private final UserProfileImageRepository images = mock(UserProfileImageRepository.class);
    private final MemberApplicationRepository applications = mock(MemberApplicationRepository.class);
    private final FileStorage storage = mock(FileStorage.class);
    private final ApplicationItems items = new ApplicationItems(images, null, null, applications, storage);

    private MemberApplicationEntity application() {
        MemberApplicationEntity application = BeanUtils.instantiateClass(MemberApplicationEntity.class);
        ReflectionTestUtils.setField(application, "userId", 1L);
        ReflectionTestUtils.setField(application, "stage", ApplicationStageCode.SIGNUP);
        return application;
    }

    @Test
    @DisplayName("반려하면 지금 사진을 남기고, 승인하면 지금 쓰지 않는 파일만 지운다")
    void keepAndRelease() {
        MemberApplicationEntity application = application();
        List<UserProfileImageEntity> atReject = List.of(UserProfileImageEntity.create(1L, "u/a.jpg", 1, false), UserProfileImageEntity.create(1L, "u/b.jpg", 2, false));
        when(images.findByUserIdOrderBySortOrderAsc(1L)).thenReturn(atReject);
        items.keepPhotos(application);
        assertThat(application.keptPhotos()).containsExactly("u/a.jpg", "u/b.jpg");

        when(images.findByUserIdOrderBySortOrderAsc(1L)).thenReturn(List.of(UserProfileImageEntity.create(1L, "u/b.jpg", 1, false)));
        when(applications.findByUserIdAndPhotoKeysNotNull(1L)).thenReturn(List.of(application));
        TransactionSynchronizationManager.initSynchronization();
        try {
            items.releasePhotos(1L, ApplicationStageCode.SIGNUP);
            TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }

        assertThat(application.keptPhotos()).isEmpty();
        verify(storage).delete("u/a.jpg");
        verify(storage, never()).delete("u/b.jpg");
    }
}
