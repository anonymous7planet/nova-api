-- 관리자가 이름(전체 일치)으로 회원을 찾는다. 실명은 암호화해 저장하므로 검색용 해시를 둔다. 기존 회원은 서버가 켜질 때 채운다
alter table tb_user_privacy
    add column name_hash varchar(100) null comment '실명 해시 (검색용)';
create index idx_user_privacy_name_hash on tb_user_privacy (name_hash);
