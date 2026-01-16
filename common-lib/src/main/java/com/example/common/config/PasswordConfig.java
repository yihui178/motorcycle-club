// common-lib/src/main/java/com/example/common/config/PasswordEncoderConfig.java
package com.example.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 密码编码器统一配置
 * 所有服务共享此配置，确保密码编码强度一致
 */
@Configuration
public class PasswordConfig {

    /**
     * BCrypt 强度常量
     */
    public static final int BCRYPT_STRENGTH = 10;

    /**
     * 全局密码编码器
     * 使用 BCrypt 算法，强度为 10
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(BCRYPT_STRENGTH);
    }
}