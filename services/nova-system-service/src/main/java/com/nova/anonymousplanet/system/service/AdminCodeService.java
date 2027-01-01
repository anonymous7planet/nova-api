package com.nova.anonymousplanet.system.service;

import com.nova.anonymousplanet.core.exception.NovaApplicationException;
import com.nova.anonymousplanet.core.exception.category.BadRequestException;
import com.nova.anonymousplanet.core.exception.category.ConflictException;
import com.nova.anonymousplanet.core.exception.category.NotFoundException;
import com.nova.anonymousplanet.security.activity.AdminActivityContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.security.permission.AdminPermissions;
import com.nova.anonymousplanet.system.dto.v1.AdminCodeDto;
import com.nova.anonymousplanet.system.entity.CommonCodeEntity;
import com.nova.anonymousplanet.system.exception.SystemErrorCode;
import com.nova.anonymousplanet.system.repository.CommonCodeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.service
 * fileName : AdminCodeService
 * author : Jinhong Min
 * date : 2026-12-24
 * description : DB 공통 코드 관리. 조회는 매니저 이상(NovaAdminAccessInterceptor), 추가·수정·숨김은 관리자 이상. 저장된 값의 이름을 잃지 않도록 삭제는 없다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-24      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
public class AdminCodeService {

    private static final Sort DISPLAY_ORDER = Sort.by("sortOrder", "codeId");

    private final CommonCodeRepository commonCodeRepository;

    /** 숨긴 것까지 트리로 조회. 그룹을 비우면 모든 그룹 */
    @Transactional(readOnly = true)
    public List<AdminCodeDto.CodeResponse> getCodes(String groupCode) {
        List<CommonCodeEntity> codes = groupCode == null || groupCode.isBlank()
                ? commonCodeRepository.findAll(DISPLAY_ORDER)
                : commonCodeRepository.findAllByGroupCode(groupCode, DISPLAY_ORDER);
        // 한 번에 읽어 메모리에서 묶는다 (하위 코드마다 DB 를 다시 읽지 않는다)
        Map<String, List<CommonCodeEntity>> children = codes.stream().filter(code -> code.getParent() != null)
                .collect(Collectors.groupingBy(code -> code.getParent().getCodeId()));
        return codes.stream().filter(code -> code.getParent() == null).map(code -> tree(code, children)).toList();
    }

    private static AdminCodeDto.CodeResponse tree(CommonCodeEntity code, Map<String, List<CommonCodeEntity>> children) {
        return AdminCodeDto.CodeResponse.of(code,
                children.getOrDefault(code.getCodeId(), List.of()).stream().map(child -> tree(child, children)).toList());
    }

    @Transactional
    @CacheEvict(cacheNames = {"commonCodeTree", "commonCodeName"}, allEntries = true)
    public AdminCodeDto.CodeResponse create(UserInfo operator, AdminCodeDto.CreateRequest request) {
        AdminActivityContext.target(request.codeId());
        AdminPermissions.requireSuperAdmin(operator);
        if (commonCodeRepository.existsById(request.codeId())) {
            throw alreadyExists(request.codeId());
        }
        CommonCodeEntity parent = request.parentCodeId() == null ? null : commonCodeRepository.findByCodeId(request.parentCodeId())
                .filter(found -> found.getGroupCode().equals(request.groupCode()))
                .orElseThrow(() -> new BadRequestException(SystemErrorCode.INVALID_PARENT_CODE).messageArgs(request.parentCodeId()));
        CommonCodeEntity code;
        try {
            code = commonCodeRepository.saveAndFlush(CommonCodeEntity.create(request.codeId(), request.groupCode(),
                    request.name(), request.nameEn(), request.nameJa(), request.nameZh(), parent, request.sortOrder()));
        } catch (DataIntegrityViolationException e) { // 같은 코드를 동시에 추가했다
            throw alreadyExists(request.codeId());
        }
        AdminActivityContext.change("그룹", null, code.getGroupCode());
        AdminActivityContext.change("한국어 이름", null, code.getCodeName());
        return AdminCodeDto.CodeResponse.of(code, List.of());
    }

    @Transactional
    @CacheEvict(cacheNames = {"commonCodeTree", "commonCodeName"}, allEntries = true)
    public AdminCodeDto.CodeResponse update(UserInfo operator, String codeId, AdminCodeDto.UpdateRequest request) {
        AdminPermissions.requireSuperAdmin(operator);
        CommonCodeEntity code = find(codeId);
        AdminActivityContext.change("한국어 이름", code.getCodeName(), request.name());
        AdminActivityContext.change("영어 이름", code.getCodeNameEn(), request.nameEn());
        AdminActivityContext.change("일본어 이름", code.getCodeNameJa(), request.nameJa());
        AdminActivityContext.change("중국어 이름", code.getCodeNameZh(), request.nameZh());
        AdminActivityContext.change("순서", code.getSortOrder() == null ? null : code.getSortOrder().toString(), request.sortOrder().toString());
        code.updateInfo(request.name(), request.nameEn(), request.nameJa(), request.nameZh(), request.sortOrder());
        return AdminCodeDto.CodeResponse.from(code);
    }

    @Transactional
    @CacheEvict(cacheNames = {"commonCodeTree", "commonCodeName"}, allEntries = true)
    public AdminCodeDto.CodeResponse changeVisibility(UserInfo operator, String codeId, boolean visible) {
        AdminPermissions.requireSuperAdmin(operator);
        CommonCodeEntity code = find(codeId);
        AdminActivityContext.change("상태", visibility(code.isVisible()), visibility(visible));
        code.changeVisibility(visible);
        return AdminCodeDto.CodeResponse.from(code);
    }

    private static String visibility(boolean visible) {
        return visible ? "표시" : "숨김";
    }

    private CommonCodeEntity find(String codeId) {
        return commonCodeRepository.findByCodeId(codeId)
                .orElseThrow(() -> new NotFoundException(SystemErrorCode.CODE_NOT_FOUND).messageArgs(codeId));
    }

    private static NovaApplicationException alreadyExists(String codeId) {
        return new ConflictException(SystemErrorCode.CODE_ALREADY_EXISTS).messageArgs(codeId);
    }
}
