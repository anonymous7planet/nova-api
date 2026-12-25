package com.nova.anonymousplanet.auth.member.service;

import com.nova.anonymousplanet.auth.member.constant.SurveyCategoryCode;
import com.nova.anonymousplanet.auth.member.constant.SurveyCompareCode;
import com.nova.anonymousplanet.auth.member.entity.SurveyQuestionEntity;
import com.nova.anonymousplanet.auth.member.repository.SurveyAnswerRepository;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.service
 * fileName : SurveyMatch
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 두 회원의 설문 답변이 비슷한 정도
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 *
 * score   : 비슷한 정도 (0~100). 중요도가 큰 문항일수록 크게 반영한다
 * count   : 두 회원이 함께 답한 문항 수
 * similar : 생각이 비슷한 분류. 비슷한 것부터 최대 3개
 */
public record SurveyMatch(int score, int count, List<SurveyCategoryCode> similar) {

    static final SurveyMatch NONE = new SurveyMatch(0, 0, List.of());

    /** 함께 답한 문항이 이보다 적으면 우연히 같은 것일 수 있어 점수에 넣지 않는다 */
    static final int MIN_COUNT = 5;
    private static final int MAX_COUNT = 30;
    private static final int MIN_WEIGHT = 10;
    private static final int MAX_WEIGHT = 40;

    /** 한두 문항만으로 비슷하다고 알려 주면 상대가 무엇을 골랐는지 드러난다 */
    private static final int SIMILAR_MIN_COUNT = 3;
    private static final double SIMILAR_MIN_RATE = 0.7;
    private static final int SIMILAR_LIMIT = 3;

    /** mine 은 내가 답한 문항과 답, theirs 는 상대가 답한 문항 번호와 보기 번호 */
    static SurveyMatch of(List<SurveyAnswerRepository.Row> mine, Map<Long, Integer> theirs) {
        Sum total = new Sum();
        Map<SurveyCategoryCode, Sum> categories = new EnumMap<>(SurveyCategoryCode.class);
        for (SurveyAnswerRepository.Row row : mine) {
            SurveyQuestionEntity question = row.question();
            Integer choice = theirs.get(question.getId());
            if (choice != null) {
                double similarity = similarity(question.getCompare(), row.answer().getChoiceNo(), choice, question.getChoices().size());
                total.add(question.getImportance(), similarity);
                categories.computeIfAbsent(question.getCategory(), category -> new Sum()).add(question.getImportance(), similarity);
            }
        }
        if (total.count < MIN_COUNT) {
            return new SurveyMatch((int) Math.round(total.rate() * 100), total.count, List.of());
        }
        List<SurveyCategoryCode> similar = categories.entrySet().stream()
                .filter(entry -> entry.getValue().count >= SIMILAR_MIN_COUNT && entry.getValue().rate() >= SIMILAR_MIN_RATE)
                .sorted(Comparator.comparingDouble(entry -> -entry.getValue().rate()))
                .limit(SIMILAR_LIMIT).map(Map.Entry::getKey).toList();
        return new SurveyMatch((int) Math.round(total.rate() * 100), total.count, similar);
    }

    /** 설문이 총점을 바꾸는 정도 (%). 5개면 10, 30개부터 40이고 그 사이는 고르게 늘어난다 */
    int weight() {
        if (count < MIN_COUNT) {
            return 0;
        }
        return MIN_WEIGHT + (Math.min(count, MAX_COUNT) - MIN_COUNT) * (MAX_WEIGHT - MIN_WEIGHT) / (MAX_COUNT - MIN_COUNT);
    }

    /** 같은 보기면 1. CLOSE 는 보기가 멀어질수록 줄어 양 끝이면 0 */
    static double similarity(SurveyCompareCode compare, int mine, int theirs, int choices) {
        if (mine == theirs) {
            return 1;
        }
        return compare == SurveyCompareCode.CLOSE ? 1 - Math.abs(mine - theirs) / (double) (choices - 1) : 0;
    }

    private static class Sum {

        private int count;
        private int importance;
        private double matched;

        private void add(int importance, double similarity) {
            this.count++;
            this.importance += importance;
            this.matched += importance * similarity;
        }

        private double rate() {
            return importance == 0 ? 0 : matched / importance;
        }
    }
}
