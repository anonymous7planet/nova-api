-- 소개팅/맞선은 프로필 사진 중 1장이 증명사진이어야 한다. 이미 올린 사진은 어느 것이 증명사진인지 알 수 없어 모두 N (2026-12-27)
ALTER TABLE tb_profile_image
  ADD COLUMN id_photo_yn varchar(1) NOT NULL DEFAULT 'N' COMMENT '증명사진 여부 (회원마다 최대 1장)' AFTER isMain;
