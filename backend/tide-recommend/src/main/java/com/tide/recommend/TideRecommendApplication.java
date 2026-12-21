package com.tide.recommend;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(scanBasePackages = "com.tide")
@MapperScan("com.tide.recommend.mapper")
@EnableFeignClients
@EnableScheduling
public class TideRecommendApplication {

    public static void main(String[] args) {
        SpringApplication.run(TideRecommendApplication.class, args);
        System.out.println("推荐服务启动成功: http://localhost:8084");
    }
}
