package com.nova.anonymousplanet.member.repository;

import com.nova.anonymousplanet.member.constant.ApplicationStageCode;
import com.nova.anonymousplanet.member.entity.MemberApplicationEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MemberApplicationRepository extends JpaRepository<MemberApplicationEntity, Long> {

    Optional<MemberApplicationEntity> findFirstByUserIdAndStageOrderByIdDesc(Long userId, ApplicationStageCode stage);

    List<MemberApplicationEntity> findByUserIdAndStageOrderByIdDesc(Long userId, ApplicationStageCode stage);
}
