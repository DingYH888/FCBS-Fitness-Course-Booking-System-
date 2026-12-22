package com.yuhao.fitness.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;

/**
 * Spring Security 正式配置：表单登录 + 角色隔离 + CSRF 防护。
 * <p>
 * 说明：
 * 1) 保留默认 CSRF 防护，所有 POST 表单必须使用 th:action（Thymeleaf 会自动注入 _csrf 隐藏域）；
 * 2) 不配置 maximumSessions，即关闭会话并发控制（课程设计不需要）；
 * 3) 登录成功后由 successHandler 按角色分流，defaultSuccessUrl 仅作为兜底声明，实际被 successHandler 覆盖。
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    /** 放行的静态资源与公开页面 */
    private static final String[] PUBLIC_URLS = {
            "/", "/login", "/register", "/css/**", "/js/**", "/upload/**", "/error"
    };

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(PUBLIC_URLS).permitAll()
                        // 课程浏览对游客开放；前台预约、取消、我的预约仅学员可用（管理员只读浏览课程）
                        .requestMatchers(HttpMethod.GET, "/portal/courses", "/portal/courses/**").permitAll()
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        .requestMatchers("/portal/reservations/**").hasRole("STUDENT")
                        .requestMatchers("/portal/**").hasAnyRole("ADMIN", "STUDENT")
                        .anyRequest().authenticated())
                .formLogin(form -> form
                        .loginPage("/login")
                        .loginProcessingUrl("/login")
                        .defaultSuccessUrl("/portal/courses", true)
                        .successHandler(roleBasedSuccessHandler())
                        .failureUrl("/login?error")
                        .permitAll())
                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/login?logout")
                        .invalidateHttpSession(true)
                        .deleteCookies("JSESSIONID")
                        .permitAll())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
                .csrf(Customizer.withDefaults());
        return http.build();
    }

    /**
     * 按角色分流登录后的落地页：ADMIN → 后台课程管理，其余 → 前台课程列表。
     */
    private AuthenticationSuccessHandler roleBasedSuccessHandler() {
        return (request, response, authentication) -> {
            boolean admin = authentication.getAuthorities().stream()
                    .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
            response.sendRedirect(admin ? "/admin/courses" : "/portal/courses");
        };
    }
}
