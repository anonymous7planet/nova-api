package com.nova.anonymousplanet.system.sample;

import com.nova.anonymousplanet.system.constant.DisplayAudienceCode;
import com.nova.anonymousplanet.system.constant.DisplayShapeCode;
import com.nova.anonymousplanet.system.constant.DisplaySiteCode;
import com.nova.anonymousplanet.system.constant.FaqCategoryCode;
import com.nova.anonymousplanet.system.dto.v1.AdminDisplayDto;
import com.nova.anonymousplanet.system.dto.v1.FaqDto;
import com.nova.anonymousplanet.system.dto.v1.NoticeDto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system.sample
 * fileName : SampleContents
 * author : Jinhong Min
 * date : 2026-12-26
 * description : 샘플 공지사항·팝업·배너·FAQ 의 내용. 앱(NOVA_APP)과 광고 사이트(NOVA_WEB) 것을 따로 둔다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-26      Jinhong Min      최초 생성
 * ==============================================
 */
final class SampleContents {

    /** 관리자 화면에서 숨긴 상태를 볼 수 있게 하나씩 숨겨 둔다 (목록에서의 위치) */
    static final int HIDDEN_NOTICE = 6;
    static final int HIDDEN_DISPLAY = 7;
    static final int HIDDEN_FAQ = 6;

    private SampleContents() {
    }

    /** 일본어·중국어가 없는 것은 한국어로 보이는지 확인하는 용도다 */
    static List<NoticeDto.SaveRequest> notices(LocalDateTime now) {
        return List.of(
                notice(DisplaySiteCode.NOVA_APP, "Nova앱 이용 안내", "Welcome to Nova", "Novaアプリのご案内", "Nova应用使用指南",
                        "Nova앱을 찾아 주셔서 감사합니다.\n매일 새로운 사람을 소개해 드립니다.",
                        "Thank you for using Nova.\nWe introduce new people every day.",
                        "Novaをご利用いただきありがとうございます。\n毎日新しい人をご紹介します。",
                        "感谢您使用Nova。\n我们每天为您介绍新的朋友。", true, now.minusDays(28)),
                notice(DisplaySiteCode.NOVA_APP, "개인정보 처리방침 변경 안내", "Privacy policy update", null, null,
                        "개인정보 처리방침이 일부 바뀝니다.\n바뀐 내용은 다음 달 1일부터 적용됩니다.",
                        "Our privacy policy will change.\nThe update takes effect on the 1st of next month.",
                        null, null, true, now.minusDays(10)),
                notice(DisplaySiteCode.NOVA_APP, "채팅에서 사진을 보낼 수 있어요", "You can now send photos in chat", "チャットで写真を送れます", "聊天中可以发送照片了",
                        "친구와 채팅할 때 사진을 보낼 수 있습니다.",
                        "You can now send photos to your friends in chat.",
                        "友だちとのチャットで写真を送れるようになりました。",
                        "现在可以在聊天中向好友发送照片。", false, now.minusDays(7)),
                notice(DisplaySiteCode.NOVA_APP, "맞선 회원 설문이 시작됐어요", "Daily survey for matchmaking members", null, null,
                        "하루 세 개의 질문에 답하면 더 잘 맞는 사람을 소개해 드립니다.",
                        "Answer three questions a day to get better introductions.",
                        null, null, false, now.minusDays(4)),
                notice(DisplaySiteCode.NOVA_APP, "안전한 만남을 위한 안내", "Tips for meeting safely", "安全に会うためのご案内", "安全见面指南",
                        "첫 만남은 사람이 많은 곳에서 하세요.\n돈을 요구하면 바로 신고해 주세요.",
                        "Meet in a public place the first time.\nReport anyone who asks for money.",
                        "初めて会うときは人の多い場所を選びましょう。\nお金を求められたらすぐに通報してください。",
                        "首次见面请选择人多的地方。\n如有人索要钱财，请立即举报。", false, now.minusDays(2)),
                notice(DisplaySiteCode.NOVA_APP, "정기 점검 안내", "Scheduled maintenance", "定期メンテナンスのお知らせ", "定期维护通知",
                        "새벽 2시부터 4시까지 서비스를 이용할 수 없습니다.",
                        "The service will be unavailable from 2 AM to 4 AM.",
                        "午前2時から4時までサービスをご利用いただけません。",
                        "凌晨2点至4点期间服务将暂停。", false, now.plusDays(3)),
                notice(DisplaySiteCode.NOVA_APP, "숨긴 공지 예시", "Hidden notice example", null, null,
                        "관리자 화면에서만 보이는 공지입니다.",
                        "This notice is visible only to admins.",
                        null, null, false, now.minusDays(1)),
                notice(DisplaySiteCode.NOVA_WEB, "Nova 사이트를 열었습니다", "The Nova website is open", "Novaサイトを公開しました", "Nova网站已上线",
                        "Nova를 소개하는 사이트를 열었습니다.\n궁금한 점은 1:1 문의로 보내 주세요.",
                        "Our website is now open.\nSend us your questions through the inquiry page.",
                        "Novaの紹介サイトを公開しました。\nご質問はお問い合わせからお送りください。",
                        "Nova介绍网站已上线。\n如有疑问，请通过咨询页面联系我们。", true, now.minusDays(20)),
                notice(DisplaySiteCode.NOVA_WEB, "고객센터 운영 시간 안내", "Support hours", null, null,
                        "평일 오전 10시부터 오후 6시까지 답변해 드립니다.",
                        "We reply on weekdays from 10 AM to 6 PM.",
                        null, null, false, now.minusDays(9)),
                notice(DisplaySiteCode.NOVA_WEB, "제휴 문의 안내", "Partnership inquiries", null, null,
                        "제휴 제안은 1:1 문의의 제휴 분류로 보내 주세요.",
                        "Please send partnership proposals through the inquiry page.",
                        null, null, false, now.minusDays(3)));
    }

    /** 노출 중, 예약, 종료, 꺼짐이 모두 있다 */
    static List<AdminDisplayDto.SaveRequest> displays(LocalDateTime now) {
        return List.of(
                display(DisplaySiteCode.NOVA_APP, DisplayShapeCode.CENTER_POPUP, DisplayAudienceCode.ALL, "안전한 만남 약속", "Meet safely",
                        "첫 만남은 사람이 많은 곳에서 하세요.", "Meet in a public place the first time.", "자세히 보기", "See more", "/notices",
                        now.minusDays(5), now.plusDays(60), 1),
                display(DisplaySiteCode.NOVA_APP, DisplayShapeCode.BOTTOM_POPUP, DisplayAudienceCode.MEMBER, "프로필을 완성해 보세요", "Complete your profile",
                        "취미와 소개 글을 채우면 더 잘 맞는 사람을 소개받을 수 있어요.", "Add hobbies and an introduction to get better matches.", null, null, null,
                        now.minusDays(5), now.plusDays(60), 2),
                display(DisplaySiteCode.NOVA_APP, DisplayShapeCode.BOTTOM_POPUP, DisplayAudienceCode.GUEST, "지금 가입해 보세요", "Join now",
                        "가입하면 매일 새로운 사람을 소개해 드려요.", "Sign up and meet new people every day.", null, null, null,
                        now.minusDays(5), now.plusDays(60), 3),
                display(DisplaySiteCode.NOVA_APP, DisplayShapeCode.TOP_BANNER, DisplayAudienceCode.ALL, "채팅에서 사진을 보낼 수 있어요", "You can now send photos in chat",
                        null, null, "보기", "View", "/notices",
                        now.minusDays(5), now.plusDays(60), 1),
                display(DisplaySiteCode.NOVA_APP, DisplayShapeCode.TOP_BANNER, DisplayAudienceCode.MEMBER, "오늘의 소개를 확인해 보세요", "Check today's introductions",
                        null, null, null, null, null,
                        now.minusDays(5), now.plusDays(60), 2),
                display(DisplaySiteCode.NOVA_APP, DisplayShapeCode.CENTER_POPUP, DisplayAudienceCode.ALL, "예약한 팝업 예시", "Scheduled popup example",
                        "일주일 뒤부터 보입니다.", "This popup starts in a week.", null, null, null,
                        now.plusDays(7), now.plusDays(14), 4),
                display(DisplaySiteCode.NOVA_APP, DisplayShapeCode.TOP_BANNER, DisplayAudienceCode.ALL, "끝난 배너 예시", "Ended banner example",
                        null, null, null, null, null,
                        now.minusDays(20), now.minusDays(10), 5),
                display(DisplaySiteCode.NOVA_APP, DisplayShapeCode.CENTER_POPUP, DisplayAudienceCode.ALL, "꺼 둔 팝업 예시", "Hidden popup example",
                        "관리자 화면에서만 보입니다.", "Visible only to admins.", null, null, null,
                        now.minusDays(5), now.plusDays(60), 6),
                display(DisplaySiteCode.NOVA_WEB, DisplayShapeCode.CENTER_POPUP, DisplayAudienceCode.ALL, "Nova앱이 곧 나옵니다", "Nova is coming soon",
                        "가장 먼저 소식을 받아 보세요.", "Be the first to hear from us.", "공지 보기", "View notices", "/notices",
                        now.minusDays(5), now.plusDays(60), 1),
                display(DisplaySiteCode.NOVA_WEB, DisplayShapeCode.TOP_BANNER, DisplayAudienceCode.ALL, "궁금한 점은 1:1 문의로 보내 주세요", "Send us your questions",
                        null, null, null, null, null,
                        now.minusDays(5), now.plusDays(60), 1));
    }

    static List<FaqDto.SaveRequest> faqs() {
        return List.of(
                faq(DisplaySiteCode.NOVA_APP, FaqCategoryCode.SERVICE, 1, "소개는 하루에 몇 명까지 받나요?", "How many introductions do I get a day?",
                        "매일 새로운 사람을 소개해 드립니다. 오늘 소개는 자정에 바뀝니다.",
                        "We introduce new people every day. The list changes at midnight."),
                faq(DisplaySiteCode.NOVA_APP, FaqCategoryCode.ACCOUNT, 2, "비밀번호를 잊어버렸어요", "I forgot my password",
                        "로그인 화면의 비밀번호 찾기에서 이메일로 인증번호를 받아 새로 정할 수 있습니다.",
                        "Use the password reset on the login screen. We will email you a code."),
                faq(DisplaySiteCode.NOVA_APP, FaqCategoryCode.ACCOUNT, 3, "탈퇴하면 정보는 언제 지워지나요?", "When is my data deleted after I leave?",
                        "탈퇴하고 6개월이 지나면 개인정보를 되돌릴 수 없게 지웁니다.",
                        "Your personal data is permanently deleted 6 months after you leave."),
                faq(DisplaySiteCode.NOVA_APP, FaqCategoryCode.MATCHING, 4, "친구 요청은 언제까지 받을 수 있나요?", "How long is a friend request valid?",
                        "요청을 받고 7일 안에 수락하거나 거절할 수 있습니다.",
                        "You can accept or decline within 7 days."),
                faq(DisplaySiteCode.NOVA_APP, FaqCategoryCode.MATCHING, 5, "친구를 끊으면 채팅은 어떻게 되나요?", "What happens to the chat if I unfriend someone?",
                        "지난 대화는 볼 수 있지만 새로 보낼 수는 없습니다.",
                        "You can read past messages but cannot send new ones."),
                faq(DisplaySiteCode.NOVA_APP, FaqCategoryCode.SAFETY, 6, "신고하면 상대가 알 수 있나요?", "Will they know that I reported them?",
                        "아니요. 누가 신고했는지 알려 주지 않습니다.",
                        "No. We never tell them who reported."),
                faq(DisplaySiteCode.NOVA_APP, FaqCategoryCode.OTHER, 7, "숨긴 질문 예시", "Hidden question example",
                        "관리자 화면에서만 보입니다.",
                        "Visible only to admins."),
                faq(DisplaySiteCode.NOVA_WEB, FaqCategoryCode.SERVICE, 1, "Nova는 어떤 서비스인가요?", "What is Nova?",
                        "나이와 성향에 맞춰 소개팅과 맞선 상대를 소개해 드리는 앱입니다.",
                        "Nova is an app that introduces dates and marriage partners who suit you."),
                faq(DisplaySiteCode.NOVA_WEB, FaqCategoryCode.SERVICE, 2, "소개팅과 맞선은 무엇이 다른가요?", "What is the difference between dating and matchmaking?",
                        "소개팅은 편한 만남, 맞선은 결혼을 생각하는 만남입니다. 나이에 따라 고를 수 있습니다.",
                        "Dating is casual, and matchmaking is for marriage. Your options depend on your age."),
                faq(DisplaySiteCode.NOVA_WEB, FaqCategoryCode.ACCOUNT, 3, "누가 가입할 수 있나요?", "Who can join?",
                        "만 19세 이상이면 가입할 수 있습니다. 나이 제한은 바뀔 수 있습니다.",
                        "Anyone aged 19 or older can join. The age limit may change."),
                faq(DisplaySiteCode.NOVA_WEB, FaqCategoryCode.SAFETY, 4, "대화 내용은 안전한가요?", "Are my conversations safe?",
                        "대화 글은 암호화해서 저장합니다.",
                        "Chat messages are stored encrypted."),
                faq(DisplaySiteCode.NOVA_WEB, FaqCategoryCode.OTHER, 5, "제휴 문의는 어디로 하나요?", "Where can I send a partnership proposal?",
                        "1:1 문의에서 제휴 분류를 골라 보내 주세요.",
                        "Choose the partnership category on the inquiry page."));
    }

    private static NoticeDto.SaveRequest notice(DisplaySiteCode site, String title, String titleEn, String titleJa, String titleZh,
                                                String content, String contentEn, String contentJa, String contentZh,
                                                boolean pinned, LocalDateTime publishAt) {
        return new NoticeDto.SaveRequest(site, title, titleEn, titleJa, titleZh, content, contentEn, contentJa, contentZh, pinned, publishAt);
    }

    private static AdminDisplayDto.SaveRequest display(DisplaySiteCode site, DisplayShapeCode shape, DisplayAudienceCode audience,
                                                       String title, String titleEn, String content, String contentEn,
                                                       String buttonText, String buttonTextEn, String linkUrl,
                                                       LocalDateTime startAt, LocalDateTime endAt, int sortOrder) {
        return new AdminDisplayDto.SaveRequest(site, shape, audience, title, titleEn, null, null, content, contentEn, null, null,
                buttonText, buttonTextEn, null, null, linkUrl, startAt, endAt, sortOrder, null);
    }

    private static FaqDto.SaveRequest faq(DisplaySiteCode site, FaqCategoryCode category, int sortOrder, String question, String questionEn,
                                          String answer, String answerEn) {
        return new FaqDto.SaveRequest(site, category, question, questionEn, null, null, answer, answerEn, null, null, sortOrder);
    }
}
