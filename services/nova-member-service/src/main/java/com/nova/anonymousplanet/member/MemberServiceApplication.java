package com.nova.anonymousplanet.member;

import com.nova.anonymousplanet.client.account.AccountInternalClient;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.member
 * fileName : MemberServiceApplication
 * author : Jinhong Min
 * date : 2026-12-27
 * description : 회원 서비스 시작점
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-12-27      Jinhong Min      최초 생성
 * ==============================================
 */
@EnableFeignClients(basePackageClasses = {MemberServiceApplication.class, AccountInternalClient.class})
@EnableDiscoveryClient
@SpringBootApplication
public class MemberServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(MemberServiceApplication.class, args);
    }
}
