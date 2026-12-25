package com.nova.anonymousplanet.auth.member.sample;

import com.nova.anonymousplanet.auth.member.constant.SurveyCategoryCode;
import com.nova.anonymousplanet.auth.member.constant.SurveyCompareCode;
import com.nova.anonymousplanet.auth.member.dto.v1.SurveyQuestionDto;
import com.nova.anonymousplanet.auth.member.entity.SurveyQuestionEntity;

import java.util.Arrays;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.member.sample
 * fileName : SampleSurveyQuestions
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 샘플 설문 문항 15개 (5개 분류에 3개씩)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
final class SampleSurveyQuestions {

    /** 분류|비교 방법|중요도|질문|영어 질문|보기=영어 보기|... */
    private static final String QUESTIONS = """
            MARRIAGE|SAME|3|결혼하고 싶은 시기는 언제인가요?|When would you like to get married?|1년 안에=Within a year|2~3년 안에=In 2 to 3 years|좋은 사람을 만나면 언제든=Whenever I meet the right person|아직 정하지 않았어요=Not decided yet
            MARRIAGE|SAME|2|부부는 어떤 사이여야 한다고 생각하나요?|What should a married couple be like?|친구 같은 사이=Like friends|연인 같은 사이=Like lovers|동료 같은 사이=Like partners|가족 같은 편안한 사이=Comfortable like family
            MARRIAGE|SAME|1|결혼식은 어떤 모습이면 좋겠나요?|What kind of wedding would you like?|많은 하객과 함께하는 결혼식=A big wedding|가까운 사람만 모인 작은 결혼식=A small wedding|여행지에서 하는 결혼식=A destination wedding|결혼식은 없어도 괜찮아요=No wedding is fine
            DATING|CLOSE|2|연락은 얼마나 자주 하는 것이 좋나요?|How often should couples keep in touch?|틈날 때마다=Whenever possible|하루 몇 번=A few times a day|하루 한 번=Once a day|필요할 때만=Only when needed
            DATING|CLOSE|2|만나는 횟수는 얼마가 좋나요?|How often should couples meet?|거의 매일=Almost every day|일주일에 2~3번=2 to 3 times a week|일주일에 한 번=Once a week|서로 편할 때=Whenever it suits us
            DATING|SAME|1|좋아하는 데이트는 무엇인가요?|What is your favorite kind of date?|맛집과 카페=Restaurants and cafes|영화·공연·전시=Movies, shows, exhibitions|야외 활동=Outdoor activities|집에서 편하게=Relaxing at home
            MONEY|SAME|3|결혼하면 돈 관리는 어떻게 하고 싶나요?|How would you manage money after marriage?|모두 합쳐 함께 관리=Combine everything|생활비만 함께, 나머지는 각자=Share living costs only|각자 따로 관리=Manage separately|잘하는 한 사람이 관리=One person manages it
            MONEY|CLOSE|2|월급에서 얼마나 저축하고 싶나요?|How much of your pay would you save?|절반 이상=More than half|30~50%=30 to 50%|10~30%=10 to 30%|그때그때 달라요=It depends
            MONEY|SAME|1|돈을 쓸 때 어떤 편인가요?|How do you usually spend money?|꼭 필요한 것만 사요=Only what I need|비교하고 알뜰하게 사요=I compare and save|좋은 것은 값이 비싸도 사요=I pay more for quality|마음에 들면 바로 사요=I buy what I like
            LIFESTYLE|CLOSE|2|보통 몇 시에 자나요?|What time do you usually go to bed?|밤 10시 전=Before 10 pm|밤 10~12시=10 pm to midnight|새벽 12~2시=Midnight to 2 am|새벽 2시 이후=After 2 am
            LIFESTYLE|CLOSE|2|집은 얼마나 자주 청소하나요?|How often do you clean your home?|매일=Every day|일주일에 2~3번=2 to 3 times a week|일주일에 한 번=Once a week|지저분해지면=When it gets messy
            LIFESTYLE|SAME|1|식사는 주로 어떻게 하나요?|How do you usually eat?|직접 요리해요=I cook|배달이나 포장=Delivery or takeout|밖에서 사 먹어요=I eat out|그날그날 달라요=It varies
            LEISURE|SAME|2|주말은 어떻게 보내고 싶나요?|How do you like to spend weekends?|집에서 쉬기=Resting at home|친구 만나기=Meeting friends|야외 활동=Outdoor activities|취미나 공부=Hobbies or studying
            LEISURE|SAME|2|여행은 어떤 방식이 좋나요?|What is your travel style?|계획대로 알차게=Packed and planned|큰 계획만 세우고=Loosely planned|발길 닿는 대로=Spontaneous|한곳에서 푹 쉬기=Staying in one place
            LEISURE|SAME|1|함께 해 보고 싶은 것은 무엇인가요?|What would you like to try together?|운동=Exercise|요리=Cooking|여행=Travel|공연이나 전시 보기=Shows or exhibitions
            """;

    private SampleSurveyQuestions() {
    }

    /** 공개한 상태로, lastOrder 다음 순서부터 */
    static List<SurveyQuestionEntity> create(int lastOrder) {
        List<String> lines = QUESTIONS.lines().toList();
        return lines.stream().map(line -> create(line.split("\\|"), lastOrder + lines.indexOf(line) + 1)).toList();
    }

    private static SurveyQuestionEntity create(String[] parts, int sortOrder) {
        List<SurveyQuestionDto.Choice> choices = Arrays.stream(parts).skip(5).map(choice -> choice.split("="))
                .map(choice -> new SurveyQuestionDto.Choice(choice[0], choice[1], null, null)).toList();
        SurveyQuestionEntity question = SurveyQuestionEntity.create(
                new SurveyQuestionDto.SaveRequest(SurveyCategoryCode.valueOf(parts[0]), parts[3], parts[4], null, null, choices), sortOrder);
        question.changeMatching(Integer.parseInt(parts[2]), SurveyCompareCode.valueOf(parts[1]));
        question.changeVisibility(true);
        return question;
    }
}
