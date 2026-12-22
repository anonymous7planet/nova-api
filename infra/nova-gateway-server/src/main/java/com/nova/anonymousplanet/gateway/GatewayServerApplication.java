package com.nova.anonymousplanet.gateway;


import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * projectName : nova-api
 * packageName : com.nova.anonymousplanet.gateway
 * fileName : GatewayServerApplication
 * author : Jinhong Min
 * date : 2025-04-09
 * description :
 * ==============================================
 * DATE            AUTHOR          NOTE
 * ----------------------------------------------
 * 2025-04-09      Jinhong Min      최초 생성
 * ==============================================
 */
@EnableDiscoveryClient
@SpringBootApplication // Boot 4는 모듈이 나뉘어 JDBC 모듈이 없으면 DataSource 자동 설정도 없다(exclude 불필요)
public class GatewayServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayServerApplication.class, args);
    }
}
