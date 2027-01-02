package com.nova.anonymousplanet.system.service;

import com.nova.anonymousplanet.core.constant.*;
import com.nova.anonymousplanet.core.constant.error.CommonErrorCode;
import com.nova.anonymousplanet.core.exception.category.NotFoundException;
import com.nova.anonymousplanet.sample.constant.BloodTypeCode;
import com.nova.anonymousplanet.sample.constant.BodyTypeCode;
import com.nova.anonymousplanet.sample.constant.EducationLevelCode;
import com.nova.anonymousplanet.sample.constant.HobbyCode;
import com.nova.anonymousplanet.sample.constant.IncomeRangeCode;
import com.nova.anonymousplanet.sample.constant.JobCategoryCode;
import com.nova.anonymousplanet.sample.constant.MaritalStatusCode;
import com.nova.anonymousplanet.sample.constant.MarriagePlanCode;
import com.nova.anonymousplanet.sample.constant.MbtiCode;
import com.nova.anonymousplanet.sample.constant.ReligionCode;
import com.nova.anonymousplanet.sample.constant.ServiceModeCode;
import com.nova.anonymousplanet.sample.constant.SpecialtyCode;
import com.nova.anonymousplanet.sample.constant.SiblingOrderCode;
import com.nova.anonymousplanet.system.dto.v1.CodeResponse;
import com.nova.anonymousplanet.system.dto.v1.CommonCodeResponse;
import com.nova.anonymousplanet.system.entity.CommonCodeEntity;
import com.nova.anonymousplanet.system.exception.SystemErrorCode;
import com.nova.anonymousplanet.system.repository.CommonCodeRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.service
 * fileName : CodeService
 * author : Jinhong Min
 * date : 2026-01-09
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-01-09      Jinhong Min      최초 생성
 * 2026-12-23      Jinhong Min      시스템 코드 이름 다국어 지원, 코드 트리 캐시를 언어별로 구분
 * ==============================================
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CodeService {

    private final CommonCodeRepository commonCodeRepository;

    private final ApplicationEventPublisher eventPublisher;

    private final MessageSource messageSource;

    // 코드 종류 이름 → 한국어 제목과 Enum 목록. 이름은 요청마다 언어에 맞게 찾는다
    private static final Map<String, SystemCodeGroup<?>> SYSTEM_CODE_MAP = new ConcurrentHashMap<>();

    @PostConstruct // 의존성 주입 후 자동 실행
    public void init() {
        SYSTEM_CODE_MAP.put("bloodType", new SystemCodeGroup<>("혈액형", BloodTypeCode.values()));
        SYSTEM_CODE_MAP.put("bodyType", new SystemCodeGroup<>("체형", BodyTypeCode.values()));
        SYSTEM_CODE_MAP.put("educationLevel", new SystemCodeGroup<>("교육수준", EducationLevelCode.values()));
        SYSTEM_CODE_MAP.put("gender", new SystemCodeGroup<>("성별", GenderCode.values()));
        SYSTEM_CODE_MAP.put("hobby", new SystemCodeGroup<>("관심사", HobbyCode.values()));
        SYSTEM_CODE_MAP.put("incomeRange", new SystemCodeGroup<>("연소득구간", IncomeRangeCode.values()));
        SYSTEM_CODE_MAP.put("jobCategory", new SystemCodeGroup<>("직업카테고리", JobCategoryCode.values()));
        SYSTEM_CODE_MAP.put("language", new SystemCodeGroup<>("언어", LanguageCode.values()));
        SYSTEM_CODE_MAP.put("loginProvider", new SystemCodeGroup<>("로그인방법", LoginProviderCode.values()));
        SYSTEM_CODE_MAP.put("maritalStatus", new SystemCodeGroup<>("결혼경험", MaritalStatusCode.values()));
        SYSTEM_CODE_MAP.put("marriagePlan", new SystemCodeGroup<>("희망결혼시기", MarriagePlanCode.values()));
        SYSTEM_CODE_MAP.put("mbti", new SystemCodeGroup<>("MBTI", MbtiCode.values()));
        SYSTEM_CODE_MAP.put("religion", new SystemCodeGroup<>("종교", ReligionCode.values()));
        SYSTEM_CODE_MAP.put("serviceMode", new SystemCodeGroup<>("이용서비스", ServiceModeCode.values()));
        SYSTEM_CODE_MAP.put("siblingOrder", new SystemCodeGroup<>("형제관계", SiblingOrderCode.values()));
        SYSTEM_CODE_MAP.put("specialty", new SystemCodeGroup<>("특기", SpecialtyCode.values()));
        SYSTEM_CODE_MAP.put("yesNo", new SystemCodeGroup<>("Yes/No", YesNoCode.values()));
    }

    public Map<String, CodeResponse.EnumCodeResponse<?>> getAllSystemCodes() {
        Map<String, CodeResponse.EnumCodeResponse<?>> responses = new HashMap<>();
        SYSTEM_CODE_MAP.forEach((enumName, group) -> responses.put(enumName, toResponse(enumName, group)));
        return responses;
    }

    public CodeResponse.EnumCodeResponse<?> getSpecificSystemCode(String enumName) {
        SystemCodeGroup<?> group = SYSTEM_CODE_MAP.get(enumName);

        if (group == null) {
            // [Nova Principle] 존재하지 않는 코드 요청 시 즉각적인 예외 전파
            throw new NotFoundException(SystemErrorCode.CODE_NOT_FOUND).messageArgs(enumName);
        }

        return toResponse(enumName, group);
    }

    /**
     * 코드 종류 하나를 현재 요청 언어로 만든다.
     * 번역 파일(i18n/messages_<언어>.properties)의 키
     * - 종류 이름: code.<종류>.title       예) code.gender.title
     * - 코드 이름: code.<종류>.<상수 이름>  예) code.gender.MALE
     */
    private <T> CodeResponse.EnumCodeResponse<T> toResponse(String enumName, SystemCodeGroup<T> group) {
        String keyPrefix = "code." + enumName + ".";
        return CodeResponse.EnumCodeResponse.of(
                translate(keyPrefix + "title", group.title()),
                group.enums(),
                baseEnum -> translate(keyPrefix + baseEnum.getName(), baseEnum.getDesc()));
    }

    /** 현재 요청 언어의 문구를 찾는다. 번역이 없으면 한국어 원본을 쓴다. */
    private String translate(String key, String korean) {
        return messageSource.getMessage(key, null, korean, LocaleContextHolder.getLocale());
    }

    /** 코드 종류 하나의 한국어 제목과 Enum 목록 */
    private record SystemCodeGroup<T>(String title, BaseEnum<T>[] enums) {
    }




    /**
     * 그룹 코드를 기반으로 최상위 코드 리스트를 조회합니다.
     * (children 필드에 의해 하위 트리까지 JPA가 로드합니다.)
     */
    @Transactional(readOnly = true)
    @Cacheable(value = "commonCodeTree", key = "#groupCode + '_' + #lang")
    public List<CommonCodeResponse> getCodeTree(String groupCode, String lang) {
        List<CommonCodeEntity> entities = commonCodeRepository.findRootCodesByGroupCode(groupCode);

        // 트랜잭션이 유지되는 여기서 children에 접근하므로 에러가 나지 않습니다.
        return entities.stream()
                .filter(CommonCodeEntity::isVisible) // 숨긴 최상위 코드는 하위 코드까지 함께 빠진다
                .map(e -> CommonCodeResponse.from(e, lang))
                .toList();
    }

    /**
     * 코드 ID와 언어 설정을 받아 해당 언어의 명칭을 반환합니다.
     * * @param codeId 조회할 코드 ID (예: H_SOCCER)
     * @param lang   언어 코드 (ko, en, ja, zh)
     * @return 해당 언어의 코드 명칭
     */
    @Transactional(readOnly = true)
    @Cacheable(value = "commonCodeName", key = "#codeId + '_' + #lang")
    public String getCodeName(String codeId, String lang) {
        return commonCodeRepository.findByCodeId(codeId)
                .map(entity -> entity.getLocaleName(lang))
                .orElse(codeId); // 코드가 없으면 ID 자체를 반환하여 에러 방지
    }

    /**
     * [참고] 만약 캐시를 사용하지 않고 직접 엔티티가 필요한 경우
     */
    @Transactional(readOnly = true)
    public CommonCodeEntity getEntity(String codeId) {
        return commonCodeRepository.findById(codeId)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 코드입니다: " + codeId));
    }


}
