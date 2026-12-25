package com.nova.anonymousplanet.auth.member.repository;

import com.nova.anonymousplanet.auth.member.entity.MemberMemoEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.repository
 * fileName : MemberMemoRepository
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 회원 운영 메모 조회
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
public interface MemberMemoRepository extends JpaRepository<MemberMemoEntity, Long> {

    /** 한 회원의 메모 (최근 순) */
    @Query(value = """
            select new com.nova.anonymousplanet.auth.member.repository.MemberMemoRepository$Row(m, writer.loginId)
            from MemberMemoEntity m
            left join UserEntity writer on writer.id = m.writtenBy
            where m.userId = :userId
            order by m.id desc
            """,
            countQuery = "select count(m) from MemberMemoEntity m where m.userId = :userId")
    Page<Row> findRows(@Param("userId") Long userId, Pageable pageable);

    Optional<MemberMemoEntity> findByIdAndUserId(Long id, Long userId);

    long countByUserId(Long userId);

    /** 메모와 쓴 관리자의 아이디를 한 번에 읽은 것 */
    record Row(MemberMemoEntity memo, String writerLoginId) {
    }
}
