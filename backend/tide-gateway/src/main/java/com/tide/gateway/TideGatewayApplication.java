package com.tide.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class TideGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(TideGatewayApplication.class, args);
        System.out.println("API网关启动成功: http://localhost:8080");
    }
}
