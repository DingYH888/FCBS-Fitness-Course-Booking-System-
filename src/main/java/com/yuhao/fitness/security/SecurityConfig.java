package com.yuhao.fitness.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Spring Security 临时骨架配置。
 * <p>
 * 当前阶段仅保证：密码加密器可用、全量放行不影响启动与页面访问。
 * 正式鉴权规则（登录页、角色隔离、CSRF）在阶段 P05 替换本配置。
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    /** 密码加密器：数据库中的 BCrypt 密文由该 Bean 校验 */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // 临时关闭 CSRF，正式阶段随表单登录一起开启
                .csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                // 表单登录暂不启用，避免自动跳转 /login
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable);
        return http.build();
    }
}
