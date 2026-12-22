package com.nova.anonymousplanet.system;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.system
 * fileName : SystemServiceApplication
 * author : Jinhong Min
 * date : 2026-01-11
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2026-01-11      Jinhong Min      최초 생성
 * ==============================================
 */
@EnableFeignClients
@EnableDiscoveryClient
@SpringBootApplication
public class SystemServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(SystemServiceApplication.class, args);
    }
}