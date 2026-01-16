package com.example.auth;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication(scanBasePackages = {
        "com.example.auth",      // 扫描本服务
        "com.example.common"     // 扫描共享模块
})
@EnableDiscoveryClient        // 启用服务注册
@EnableFeignClients           // 启用 Feign 客户端
@MapperScan("com.example.auth.mapper")
public class AuthServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(AuthServiceApplication.class, args);
    }
}