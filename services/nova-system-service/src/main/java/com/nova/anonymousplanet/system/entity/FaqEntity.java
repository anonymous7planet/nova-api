package com.nova.anonymousplanet.system.entity;

import com.nova.anonymousplanet.core.constant.YesNoCode;
import com.nova.anonymousplanet.persistence.common.BaseEntity;
import com.nova.anonymousplanet.system.constant.DisplaySiteCode;
import com.nova.anonymousplanet.system.constant.FaqCategoryCode;
import com.nova.anonymousplanet.system.dto.v1.FaqDto;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.entity
 * fileName : FaqEntity
 * author : Jinhong Min
 * date : 2026-12-25
 * description : 자주 묻는 질문(FAQ)
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-25      Jinhong Min      최초 생성
 * ==============================================
 */
@Entity
@Table(name = "tb_faq", indexes = @Index(name = "idx_faq_site_visible_sort", columnList = "site_code, visible_yn, sort_order"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FaqEntity extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "faq_id")
    private Long id;

    @Column(name = "site_code", nullable = false, length = 20, comment = "노출할 사이트 (NOVA_APP, NOVA_WEB)")
    private DisplaySiteCode site;

    @Column(name = "category_code", nullable = false, length = 20, comment = "분류 (SERVICE, ACCOUNT, MATCHING, SAFETY, OTHER)")
    private FaqCategoryCode category;

    @Column(name = "question", nullable = false, length = 200, comment = "질문 (한국어)")
    private String question;

    @Column(name = "question_en", nullable = false, length = 200, comment = "질문 (영어)")
    private String questionEn;

    @Column(name = "question_ja", length = 200, comment = "질문 (일본어)")
    private String questionJa;

    @Column(name = "question_zh", length = 200, comment = "질문 (중국어)")
    private String questionZh;

    @Column(name = "answer", nullable = false, columnDefinition = "TEXT", comment = "답변 (한국어)")
    private String answer;

    @Column(name = "answer_en", nullable = false, columnDefinition = "TEXT", comment = "답변 (영어)")
    private String answerEn;

    @Column(name = "answer_ja", columnDefinition = "TEXT", comment = "답변 (일본어)")
    private String answerJa;

    @Column(name = "answer_zh", columnDefinition = "TEXT", comment = "답변 (중국어)")
    private String answerZh;

    @Column(name = "sort_order", nullable = false, comment = "순서 (작은 수가 먼저)")
    private Integer sortOrder;

    @Column(name = "visible_yn", nullable = false, length = 1, comment = "공개 여부 (Y/N)")
    private YesNoCode visible;

    /** 새로 만들면 숨긴 상태다. 확인한 뒤 공개한다 */
    public static FaqEntity create(FaqDto.SaveRequest request) {
        FaqEntity faq = new FaqEntity();
        faq.visible = YesNoCode.NO;
        faq.update(request);
        return faq;
    }

    /** 공개 여부만 빼고 통째로 바꾼다 */
    public void update(FaqDto.SaveRequest request) {
        this.site = request.site();
        this.category = request.category();
        this.question = request.question();
        this.questionEn = request.questionEn();
        this.questionJa = request.questionJa();
        this.questionZh = request.questionZh();
        this.answer = request.answer();
        this.answerEn = request.answerEn();
        this.answerJa = request.answerJa();
        this.answerZh = request.answerZh();
        this.sortOrder = request.sortOrder();
    }

    public void changeVisibility(boolean visible) {
        this.visible = visible ? YesNoCode.YES : YesNoCode.NO;
    }

    public boolean isVisible() {
        return visible == YesNoCode.YES;
    }

    public String questionIn(String lang) {
        return DisplayEntity.pick(lang, question, questionEn, questionJa, questionZh);
    }

    public String answerIn(String lang) {
        return DisplayEntity.pick(lang, answer, answerEn, answerJa, answerZh);
    }
}
