package com.nova.anonymousplanet.member.storage;

import java.util.Optional;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth.storage
 * fileName : FileStorage
 * author : Jinhong Min
 * date : 2026-12-22
 * description : 파일 저장소. 키(예: 회원uuid/파일.jpg)로 저장·읽기·삭제한다. 로컬 디스크 구현은 LocalFileStorage, S3 같은 저장소로 바꾸려면 이 인터페이스를 구현한 빈을 등록한다
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-22      Jinhong Min      최초 생성
 * ==============================================
 */
public interface FileStorage {

    /** 같은 키가 있으면 덮어쓴다 */
    void save(String key, byte[] content);

    /** 없으면 빈 값 */
    Optional<byte[]> load(String key);

    /** 없으면 아무것도 하지 않는다 */
    void delete(String key);
}
