package com.lavven777.officesupplies.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lavven777.officesupplies.global.handler.ApiExceptionHandler.Error;
import com.lavven777.officesupplies.global.security.CustomUserDetailsService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class ApiSecurityConfig {
    @Bean
    @Order(1)
    public SecurityFilterChain apiFilterChain(HttpSecurity http, ObjectMapper mapper,
                                            CustomUserDetailsService users) throws Exception {
        http.securityMatcher("/api/**")
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/auth/csrf", "/api/auth/login").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/items", "/api/items/*/deactivation",
                                "/api/items/*/inbounds", "/api/requests/*/approval",
                                "/api/requests/*/rejection").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .requestCache(cache -> cache.disable())
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, exception) ->
                                write(mapper, response, 401, "UNAUTHENTICATED", "로그인이 필요합니다."))
                        .accessDeniedHandler((request, response, exception) ->
                                write(mapper, response, 403, "FORBIDDEN", "권한 또는 CSRF 토큰을 확인해 주세요.")))
                .formLogin(form -> form.loginProcessingUrl("/api/auth/login")
                        .usernameParameter("email").passwordParameter("password")
                        .successHandler((request, response, authentication) -> response.setStatus(204))
                        .failureHandler((request, response, exception) ->
                                write(mapper, response, 401, "INVALID_CREDENTIALS", "이메일 또는 비밀번호를 확인해 주세요.")))
                .logout(logout -> logout.logoutUrl("/api/auth/logout")
                        .invalidateHttpSession(true).deleteCookies("JSESSIONID")
                        .logoutSuccessHandler((request, response, authentication) -> response.setStatus(204)))
                .userDetailsService(users);
        return http.build();
    }

    private static void write(ObjectMapper mapper, HttpServletResponse response, int status,
                              String code, String message) throws java.io.IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        mapper.writeValue(response.getWriter(), new Error(code, message));
    }
}
