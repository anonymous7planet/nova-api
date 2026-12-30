-- 회원 기능 표를 nova-member-service 의 DB 로 옮겼다 (#227). 데이터는 옮기지 않으며 되돌릴 수 없다.
SET FOREIGN_KEY_CHECKS = 0;

DROP TABLE tb_chat_message;
DROP TABLE tb_chat_room;
DROP TABLE tb_friend_request;
DROP TABLE tb_guest_inquiry;
DROP TABLE tb_inquiry;
DROP TABLE tb_inquiry_file;
DROP TABLE tb_manual_matching;
DROP TABLE tb_matching_weight;
DROP TABLE tb_member_memo;
DROP TABLE tb_profile_image;
DROP TABLE tb_survey_answer;
DROP TABLE tb_survey_question;
DROP TABLE tb_user_block;
DROP TABLE tb_user_hobby;
DROP TABLE tb_user_ideal;
DROP TABLE tb_user_introduction;
DROP TABLE tb_user_notification;
DROP TABLE tb_user_profile;
DROP TABLE tb_user_recommendation;
DROP TABLE tb_user_report;
DROP TABLE tb_user_report_file;
DROP TABLE tb_user_report_message;
DROP TABLE tb_user_sanction;

SET FOREIGN_KEY_CHECKS = 1;
