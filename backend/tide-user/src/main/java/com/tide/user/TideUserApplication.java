package com.tide.user;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = "com.tide")
@MapperScan("com.tide.user.mapper")
public class TideUserApplication {

    public static void main(String[] args) {
        SpringApplication.run(TideUserApplication.class, args);
        System.out.println("用户服务启动成功: http://localhost:8081");
    }
}
