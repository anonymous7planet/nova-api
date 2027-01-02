package com.nova.anonymousplanet.auth;

import com.nova.anonymousplanet.client.member.MemberInternalClient;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.auth
 * fileName : AuthServiceApplication
 * author : Jinhong Min
 * date : 2025-04-11
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-04-11      Jinhong Min      최초 생성
 * ==============================================
 */
// member 의 닉네임 검색(활동 기록)만 Feign 으로 부른다. 계정 API 는 이 서비스 안에서 바로 처리한다
@EnableFeignClients(basePackageClasses = {AuthServiceApplication.class, MemberInternalClient.class})
@EnableDiscoveryClient
@SpringBootApplication
public class AuthServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(AuthServiceApplication.class, args);
    }
}
