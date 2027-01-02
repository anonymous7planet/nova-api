package com.nova.anonymousplanet.member.entity;

import com.nova.anonymousplanet.member.constant.SurveyTypeCode;
import com.nova.anonymousplanet.member.constant.SurveyCategoryCode;
import com.nova.anonymousplanet.member.constant.SurveyCompareCode;
import com.nova.anonymousplanet.member.dto.v1.SurveyQuestionDto;
import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.persistence.common.BaseEntity;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Converter;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member.entity
 * fileName : SurveyQuestionEntity
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 맞선 설문 문항. 보기는 문항과 늘 함께 읽으므로 JSON 으로 저장한다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Entity
@Table(name = "tb_survey_question", indexes = @Index(name = "idx_survey_question_order", columnList = "sort_order, question_id"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SurveyQuestionEntity extends BaseEntity {

    private static final int DEFAULT_IMPORTANCE = 2;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "question_id")
    private Long id;

    @Column(name = "category_code", nullable = false, length = 20, comment = "분류 (MARRIAGE, DATING, MONEY 등)")
    private SurveyCategoryCode category;

    @Column(name = "question", nullable = false, length = 200, comment = "질문 (한국어)")
    private String question;

    @Column(name = "question_en", nullable = false, length = 200, comment = "질문 (영어)")
    private String questionEn;

    @Column(name = "question_ja", length = 200, comment = "질문 (일본어)")
    private String questionJa;

    @Column(name = "question_zh", length = 200, comment = "질문 (중국어)")
    private String questionZh;

    @Column(name = "content", length = 200, comment = "내용 (한국어)")
    private String content;

    @Column(name = "content_en", length = 200, comment = "내용 (영어)")
    private String contentEn;

    @Column(name = "content_ja", length = 200, comment = "내용 (일본어)")
    private String contentJa;

    @Column(name = "content_zh", length = 200, comment = "내용 (중국어)")
    private String contentZh;

    @Convert(converter = ChoicesConverter.class)
    @Column(name = "choices", nullable = false, length = 4000, comment = "보기 2~4개 (JSON). 보기 번호는 1부터 차례대로")
    private List<SurveyQuestionDto.Choice> choices;

    @Column(name = "sort_order", nullable = false, comment = "묻는 순서 (작은 수가 먼저)")
    private Integer sortOrder;

    @Column(name = "importance", nullable = false, comment = "중요도 (1~3). 클수록 소개 점수에 크게 반영")
    private Integer importance;

    @Column(name = "compare_code", nullable = false, length = 10, comment = "비교 방법 (SAME: 같아야 맞음, CLOSE: 가까울수록 맞음)")
    private SurveyCompareCode compare;

    @Column(name = "visible_yn", nullable = false, length = 1, comment = "공개 여부 (Y/N)")
    private YesNoCode visible;

    @Column(name = "type_code", nullable = false, length = 10, comment = "문항 유형 (CHOICE: 객관식, TEXT: 주관식)")
    private SurveyTypeCode type;

    /** 새로 만들면 숨긴 상태다. 확인한 뒤 공개한다 */
    public static SurveyQuestionEntity create(SurveyQuestionDto.SaveRequest request, int sortOrder) {
        SurveyQuestionEntity entity = new SurveyQuestionEntity();
        entity.sortOrder = sortOrder;
        entity.importance = DEFAULT_IMPORTANCE;
        entity.compare = SurveyCompareCode.SAME;
        entity.visible = YesNoCode.NO;
        entity.update(request);
        return entity;
    }

    /** 순서, 공개 여부, 매칭 설정만 빼고 통째로 바꾼다 */
    public void update(SurveyQuestionDto.SaveRequest request) {
        this.category = request.category();
        this.question = request.question();
        this.questionEn = request.questionEn();
        this.questionJa = request.questionJa();
        this.questionZh = request.questionZh();
        this.content = request.content();
        this.contentEn = request.contentEn();
        this.contentJa = request.contentJa();
        this.contentZh = request.contentZh();
        this.type = request.type();
        this.choices = List.copyOf(request.choices());
    }

    public void changeOrder(int sortOrder) {
        this.sortOrder = sortOrder;
    }

    public void changeMatching(int importance, SurveyCompareCode compare) {
        this.importance = importance;
        this.compare = compare;
    }

    public void changeVisibility(boolean visible) {
        this.visible = visible ? YesNoCode.YES : YesNoCode.NO;
    }

    /** 이 언어의 질문. 없으면 한국어 */
    public String questionIn(String lang) {
        return SurveyQuestionDto.inLanguage(lang, question, questionEn, questionJa, questionZh);
    }

    /** 이 언어의 내용. 없으면 한국어, 한국어도 없으면 null */
    public String contentIn(String lang) {
        return SurveyQuestionDto.inLanguage(lang, content, contentEn, contentJa, contentZh);
    }

    public boolean isText() {
        return type == SurveyTypeCode.TEXT;
    }

    public boolean isVisible() {
        return visible == YesNoCode.YES;
    }

    @Converter
    static class ChoicesConverter implements AttributeConverter<List<SurveyQuestionDto.Choice>, String> {

        private static final JsonMapper JSON = JsonMapper.builder().build();
        private static final TypeReference<List<SurveyQuestionDto.Choice>> TYPE = new TypeReference<>() {
        };

        @Override
        public String convertToDatabaseColumn(List<SurveyQuestionDto.Choice> choices) {
            return choices == null ? null : JSON.writeValueAsString(choices);
        }

        @Override
        public List<SurveyQuestionDto.Choice> convertToEntityAttribute(String json) {
            return json == null ? null : JSON.readValue(json, TYPE);
        }
    }
}
