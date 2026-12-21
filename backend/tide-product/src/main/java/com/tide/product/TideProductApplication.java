package com.tide.product;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = "com.tide")
@MapperScan("com.tide.product.mapper")
public class TideProductApplication {

    public static void main(String[] args) {
        SpringApplication.run(TideProductApplication.class, args);
        System.out.println("商品服务启动成功: http://localhost:8082");
    }
}
