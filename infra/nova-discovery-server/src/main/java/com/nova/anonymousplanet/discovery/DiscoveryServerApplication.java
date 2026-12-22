package com.nova.anonymousplanet.discovery;


import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.netflix.eureka.server.EnableEurekaServer;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.discovery
 * fileName : DiscoveryServerApplication
 * author : Jinhong Min
 * date : 2025-04-07
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-04-07      Jinhong Min      최초 생성
 * ==============================================
 */
@EnableEurekaServer
@SpringBootApplication
public class DiscoveryServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(DiscoveryServerApplication.class, args);
    }
}
