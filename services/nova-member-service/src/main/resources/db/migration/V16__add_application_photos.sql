-- 반려할 때의 사진 파일을 다시 심사할 때까지 남겨 이전 사진과 비교한다. 승인·탈퇴 삭제 때 지운다
ALTER TABLE tb_member_application
    ADD COLUMN photo_keys VARCHAR(2000) NULL COMMENT '반려할 때의 사진 파일 (줄바꿈으로 구분, 다시 심사할 때까지만)';
