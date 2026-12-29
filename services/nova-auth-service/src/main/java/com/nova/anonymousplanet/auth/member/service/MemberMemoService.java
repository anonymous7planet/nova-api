package com.nova.anonymousplanet.auth.member.service;

import java.util.Objects;
import java.util.List;
import com.nova.anonymousplanet.client.account.AccountInternalClient;
import java.util.Map;
import com.nova.anonymousplanet.auth.member.repository.UserProfileRepository;
import com.nova.anonymousplanet.auth.member.entity.UserProfileEntity;
import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.exception.user.UserNotFoundException;
import com.nova.anonymousplanet.auth.member.dto.v1.MemberMemoDto;
import com.nova.anonymousplanet.auth.member.entity.MemberMemoEntity;
import com.nova.anonymousplanet.auth.member.repository.MemberMemoRepository;
import com.nova.anonymousplanet.core.constant.error.CommonErrorCode;
import com.nova.anonymousplanet.core.exception.category.ConflictException;
import com.nova.anonymousplanet.core.exception.category.ForbiddenException;
import com.nova.anonymousplanet.core.exception.category.NotFoundException;
import com.nova.anonymousplanet.core.model.response.NovaPagingResponse;
import com.nova.anonymousplanet.persistence.crypto.EncryptionProvider;
import com.nova.anonymousplanet.persistence.util.paging.NovaPagingUtils;
import com.nova.anonymousplanet.security.context.UserInfo;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : MemberMemoService
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 회원 운영 메모. 관리자끼리 회원 응대 내용을 남긴다. 고칠 수 없고, 쓴 사람과 최고관리자만 지운다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
public class MemberMemoService {

    /** 회원 한 명에게 남길 수 있는 메모 수. 자동으로 지우지 않으므로 다 차면 직접 지워야 한다 */
    static final int MAX_MEMOS = 100;

    private final MemberMemoRepository memberMemoRepository;
    private final UserProfileRepository userProfileRepository;
    private final AccountInternalClient accountClient;
    private final EncryptionProvider encryptionProvider;
    private final Clock clock;

    /** 최근 순. 없는 회원과 관리자 계정은 404 */
    @Transactional(readOnly = true)
    public NovaPagingResponse<MemberMemoDto.MemoResponse> getMemos(UserInfo operator, String userUuid, int page, int size) {
        Long userId = userProfileRepository.findIdByUserUuid(userUuid).orElseThrow(UserNotFoundException::new);
        var memos = memberMemoRepository.findByUserIdOrderByIdDesc(userId, PageRequest.of(page, size));
        Map<Long, String> loginIds = accountClient.getLoginIds(memos.stream().map(MemberMemoEntity::getWrittenBy).filter(Objects::nonNull).distinct().toList()).names();
        return NovaPagingUtils.from(memos, memo -> toResponse(operator, memo, loginIds.get(memo.getWrittenBy())));
    }

    @Transactional
    public MemberMemoDto.MemoResponse create(UserInfo operator, String userUuid, String content) {
        UserProfileEntity member = lock(userUuid); // 동시에 써도 개수 제한을 넘지 않도록 회원을 잠근다
        if (member.isPurged()) { // 개인정보를 이미 지웠으므로 새 메모는 지워지지 않고 남는다
            throw new ConflictException(AuthErrorCode.MEMBER_MEMO_PURGED);
        }
        if (memberMemoRepository.countByUserId(member.getId()) >= MAX_MEMOS) {
            throw new ConflictException(AuthErrorCode.MEMBER_MEMO_LIMIT_EXCEEDED);
        }
        MemberMemoEntity memo = memberMemoRepository.save(MemberMemoEntity.create(member.getId(), encryptionProvider.encrypt(content),
                operator.userId(), LocalDateTime.now(clock)));
        return toResponse(operator, memo, loginId(operator.userId()));
    }

    /** 쓴 사람과 최고관리자만 지운다. 다른 회원의 메모이거나 없으면 404 */
    @Transactional
    public void delete(UserInfo operator, String userUuid, Long memoId) {
        Long userId = lock(userUuid).getId();
        MemberMemoEntity memo = memberMemoRepository.findByIdAndUserId(memoId, userId)
                .orElseThrow(() -> new NotFoundException(AuthErrorCode.MEMBER_MEMO_NOT_FOUND).messageArgs(memoId));
        if (!isDeletable(operator, memo)) {
            throw new ForbiddenException(CommonErrorCode.AUTH_FORBIDDEN);
        }
        memberMemoRepository.delete(memo);
    }

    private UserProfileEntity lock(String userUuid) {
        return userProfileRepository.findByUserUuidForUpdate(userUuid).orElseThrow(UserNotFoundException::new);
    }

    private static boolean isDeletable(UserInfo operator, MemberMemoEntity memo) {
        return operator.isSuperAdmin() || memo.getWrittenBy().equals(operator.userId());
    }

    private MemberMemoDto.MemoResponse toResponse(UserInfo operator, MemberMemoEntity memo, String writerLoginId) {
        return new MemberMemoDto.MemoResponse(memo.getId(), encryptionProvider.decrypt(memo.getContent()), writerLoginId,
                memo.getWrittenAt(), isDeletable(operator, memo));
    }

    /** 번호가 null 이거나 아이디가 없으면 null */
    private String loginId(Long userId) {
        return userId == null ? null : accountClient.getLoginIds(List.of(userId)).names().get(userId);
    }
}
