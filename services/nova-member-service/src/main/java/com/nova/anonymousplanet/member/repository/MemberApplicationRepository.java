package com.nova.anonymousplanet.member.repository;

import java.util.Collection;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import com.nova.anonymousplanet.member.constant.ApplicationStatusCode;
import com.nova.anonymousplanet.member.constant.AppealStatusCode;
import com.nova.anonymousplanet.member.constant.ApplicationStageCode;
import com.nova.anonymousplanet.member.entity.MemberApplicationEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MemberApplicationRepository extends JpaRepository<MemberApplicationEntity, Long> {

    Optional<MemberApplicationEntity> findFirstByUserIdAndStageOrderByIdDesc(Long userId, ApplicationStageCode stage);

    List<MemberApplicationEntity> findByUserIdAndStageOrderByIdDesc(Long userId, ApplicationStageCode stage);

    Page<MemberApplicationEntity> findByStageAndStatus(ApplicationStageCode stage, ApplicationStatusCode status, Pageable pageable);

    Page<MemberApplicationEntity> findByStageAndAppealStatus(ApplicationStageCode stage, AppealStatusCode appealStatus, Pageable pageable);

    List<MemberApplicationEntity> findByStatusIn(Collection<ApplicationStatusCode> statuses);

    long countByStageAndStatus(ApplicationStageCode stage, ApplicationStatusCode status);
}
