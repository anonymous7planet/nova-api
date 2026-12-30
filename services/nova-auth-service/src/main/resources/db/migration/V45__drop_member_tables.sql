-- 회원 기능 표를 nova-member-service 의 DB 로 옮겼다 (#227). 데이터는 옮기지 않으며 되돌릴 수 없다.
SET FOREIGN_KEY_CHECKS = 0;

DROP TABLE IF EXISTS tb_chat_message;
DROP TABLE IF EXISTS tb_chat_room;
DROP TABLE IF EXISTS tb_friend_request;
DROP TABLE IF EXISTS tb_guest_inquiry;
DROP TABLE IF EXISTS tb_inquiry;
DROP TABLE IF EXISTS tb_inquiry_file;
DROP TABLE IF EXISTS tb_manual_matching;
DROP TABLE IF EXISTS tb_matching_weight;
DROP TABLE IF EXISTS tb_member_memo;
DROP TABLE IF EXISTS tb_profile_image;
DROP TABLE IF EXISTS tb_survey_answer;
DROP TABLE IF EXISTS tb_survey_question;
DROP TABLE IF EXISTS tb_user_block;
DROP TABLE IF EXISTS tb_user_hobby;
DROP TABLE IF EXISTS tb_user_ideal;
DROP TABLE IF EXISTS tb_user_introduction;
DROP TABLE IF EXISTS tb_user_notification;
DROP TABLE IF EXISTS tb_user_profile;
DROP TABLE IF EXISTS tb_user_recommendation;
DROP TABLE IF EXISTS tb_user_report;
DROP TABLE IF EXISTS tb_user_report_file;
DROP TABLE IF EXISTS tb_user_report_message;
DROP TABLE IF EXISTS tb_user_sanction;

SET FOREIGN_KEY_CHECKS = 1;
