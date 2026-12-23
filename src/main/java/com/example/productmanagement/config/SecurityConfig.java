package com.example.productmanagement.config;

import com.example.productmanagement.exception.ApiError;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.LoginUrlAuthenticationEntryPoint;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.AnyRequestMatcher;

import java.io.IOException;
import java.util.Map;

@Configuration
public class SecurityConfig {

    private static final Logger log = LogManager.getLogger(SecurityConfig.class);
    private final ObjectMapper objectMapper;

    public SecurityConfig(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(auth -> auth
                .requestMatchers("/login", "/register", "/css/**", "/js/**", "/error",
                        "/api/auth/csrf", "/api/auth/register", "/api/auth/login")
                .permitAll()
                .requestMatchers("/api/**").hasRole("USER")
                .anyRequest().authenticated()
        );

        http.formLogin(form -> form
                .loginPage("/login")
                .loginProcessingUrl("/api/auth/login")
                .successHandler((request, response, authentication) -> {
                    log.info("User authenticated");
                    writeJson(response, HttpServletResponse.SC_OK,
                            Map.of("username", authentication.getName()));
                })
                .failureHandler((request, response, exception) -> {
                    log.warn("Authentication failed");
                    writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Invalid username or password");
                })
        );

        http.logout(logout -> logout
                .logoutUrl("/api/auth/logout")
                .logoutSuccessHandler((request, response, authentication) ->
                        response.setStatus(HttpServletResponse.SC_NO_CONTENT))
                .deleteCookies("JSESSIONID")
        );

        // API clients receive JSON; unauthenticated page requests go to the login page.
        http.exceptionHandling(handler -> handler
                .defaultAuthenticationEntryPointFor(
                        (request, response, exception) ->
                                writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Authentication required"),
                        PathPatternRequestMatcher.withDefaults().matcher("/api/**")
                )
                .defaultAuthenticationEntryPointFor(
                        new LoginUrlAuthenticationEntryPoint("/login"),
                        AnyRequestMatcher.INSTANCE
                )
                .accessDeniedHandler((request, response, exception) ->
                        writeError(response, HttpServletResponse.SC_FORBIDDEN, "Access denied or invalid CSRF token"))
        );

        return http.build();
    }

    private void writeError(HttpServletResponse response, int status, String message) throws IOException {
        writeJson(response, status, ApiError.of(status, message));
    }

    private void writeJson(HttpServletResponse response, int status, Object body) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), body);
    }
}
