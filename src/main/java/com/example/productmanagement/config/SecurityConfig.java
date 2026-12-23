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
import org.springframework.security.web.util.matcher.AnyRequestMatcher;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

import java.io.IOException;
import java.util.Map;

@Configuration
public class SecurityConfig {
    private static final Logger log = LogManager.getLogger(SecurityConfig.class);

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, ObjectMapper mapper) throws Exception {
        http.authorizeHttpRequests(auth -> auth
                .requestMatchers("/login", "/register", "/css/**", "/js/**", "/error",
                        "/api/auth/csrf", "/api/auth/register", "/api/auth/login").permitAll()
                .requestMatchers("/api/**").hasRole("USER")
                .anyRequest().authenticated())
            .formLogin(form -> form
                .loginPage("/login").loginProcessingUrl("/api/auth/login")
                .successHandler((request, response, authentication) -> {
                    log.info("User authenticated");
                    write(response, mapper, 200, Map.of("username", authentication.getName()));
                })
                .failureHandler((request, response, exception) -> {
                    log.warn("Authentication failed");
                    write(response, mapper, 401, ApiError.of(401, "Invalid username or password"));
                }))
            .logout(logout -> logout.logoutUrl("/api/auth/logout")
                    .logoutSuccessHandler((request, response, authentication) -> response.setStatus(204))
                    .deleteCookies("JSESSIONID"))
            .exceptionHandling(ex -> ex
                    .defaultAuthenticationEntryPointFor((request, response, exception) ->
                            write(response, mapper, 401, ApiError.of(401, "Authentication required")),
                            PathPatternRequestMatcher.withDefaults().matcher("/api/**"))
                    .defaultAuthenticationEntryPointFor(new LoginUrlAuthenticationEntryPoint("/login"),
                            AnyRequestMatcher.INSTANCE)
                    .accessDeniedHandler((request, response, exception) ->
                            write(response, mapper, 403, ApiError.of(403, "Access denied or invalid CSRF token"))));
        // Session fixation protection, secure defaults and CSRF validation remain enabled.
        return http.build();
    }

    private static void write(HttpServletResponse response, ObjectMapper mapper, int status, Object body)
            throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        mapper.writeValue(response.getOutputStream(), body);
    }
}
