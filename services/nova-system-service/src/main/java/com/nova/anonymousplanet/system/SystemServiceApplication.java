package com.nova.anonymousplanet.system;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.boot.autoconfigure.AutoConfigurationExcludeFilter;
import org.springframework.boot.context.TypeExcludeFilter;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;

/**
 * projectName : Default (Template) Project
 * packageName : com.nova.anonymousplanet
 * fileName : ${NAME}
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
// TODO(auto-configuration 전환): 모든 공통 라이브러리 전환이 끝나면 이 @ComponentScan을 제거한다.
// 전환 중에는 공통 라이브러리의 auto-configuration 클래스가 스캔으로 한 번 더 등록되지 않도록 제외한다.
@ComponentScan(value = "com.nova.anonymousplanet", excludeFilters = {
        @ComponentScan.Filter(type = FilterType.CUSTOM, classes = TypeExcludeFilter.class),
        @ComponentScan.Filter(type = FilterType.CUSTOM, classes = AutoConfigurationExcludeFilter.class)
})
@EntityScan(value = "com.nova.anonymousplanet") // entity 스캔 범위 설정
@SpringBootApplication
public class SystemServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(SystemServiceApplication.class, args);
    }
}