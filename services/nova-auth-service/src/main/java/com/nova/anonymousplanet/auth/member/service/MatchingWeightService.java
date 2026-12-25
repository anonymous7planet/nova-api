package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.exception.AuthErrorCode;
import com.nova.anonymousplanet.auth.member.dto.v1.MatchingWeightDto;
import com.nova.anonymousplanet.auth.member.entity.MatchingWeightEntity;
import com.nova.anonymousplanet.auth.member.repository.MatchingWeightRepository;
import com.nova.anonymousplanet.core.exception.category.BadRequestException;
import com.nova.anonymousplanet.security.activity.AdminActivityContext;
import com.nova.anonymousplanet.security.context.UserInfo;
import com.nova.anonymousplanet.security.permission.AdminPermissions;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : MatchingWeightService
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 소개 점수 비율 조회와 변경
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
@Service
@RequiredArgsConstructor
public class MatchingWeightService {

    private static final int TOTAL = 100;

    private final MatchingWeightRepository matchingWeightRepository;

    @Transactional(readOnly = true)
    public MatchingWeightDto.WeightResponse getWeight() {
        return MatchingWeightDto.WeightResponse.from(matchingWeightRepository.getCurrent());
    }

    /** 다음 소개부터 새 비율로 계산한다. 이미 나온 소개의 점수는 그대로다 */
    @Transactional
    public MatchingWeightDto.WeightResponse updateWeight(UserInfo operator, MatchingWeightDto.UpdateRequest request) {
        AdminPermissions.requireAdmin(operator);
        if (request.total() != TOTAL) {
            throw new BadRequestException(AuthErrorCode.MATCHING_WEIGHT_TOTAL);
        }
        MatchingWeightEntity current = matchingWeightRepository.getCurrent();
        if (current.isSame(request)) { // 같은 비율이 두 번호로 나뉘면 통계에서 비교하기 어렵다
            return MatchingWeightDto.WeightResponse.from(current);
        }
        AdminActivityContext.change("관심사 비율", String.valueOf(current.getHobby()), String.valueOf(request.hobby()));
        AdminActivityContext.change("나이 비율", String.valueOf(current.getAge()), String.valueOf(request.age()));
        AdminActivityContext.change("사는 곳 비율", String.valueOf(current.getRegion()), String.valueOf(request.region()));
        AdminActivityContext.change("생활 습관 비율", String.valueOf(current.getLifestyle()), String.valueOf(request.lifestyle()));
        return MatchingWeightDto.WeightResponse.from(matchingWeightRepository.save(MatchingWeightEntity.create(request)));
    }
}
