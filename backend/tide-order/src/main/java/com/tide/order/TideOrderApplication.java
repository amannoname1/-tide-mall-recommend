package com.tide.order;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(scanBasePackages = "com.tide")
@MapperScan("com.tide.order.mapper")
@EnableScheduling
public class TideOrderApplication {

    public static void main(String[] args) {
        SpringApplication.run(TideOrderApplication.class, args);
        System.out.println("订单服务启动成功: http://localhost:8083");
    }
}
