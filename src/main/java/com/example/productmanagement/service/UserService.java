package com.example.productmanagement.service;

import com.example.productmanagement.dto.RegisterRequest;
import com.example.productmanagement.dto.UserResponse;
import com.example.productmanagement.entity.AppUser;
import com.example.productmanagement.exception.ApiException;
import com.example.productmanagement.repository.UserRepository;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
public class UserService implements UserDetailsService {
    private static final Logger log = LogManager.getLogger(UserService.class);
    private final UserRepository users;
    private final PasswordEncoder encoder;

    public UserService(UserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    @Transactional
    public UserResponse register(RegisterRequest request) {
        String username = normalize(request.username());
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Password must not exceed 72 UTF-8 bytes");
        }
        if (users.existsByUsername(username)) {
            throw new ApiException(HttpStatus.CONFLICT, "Username already exists");
        }
        try {
            AppUser user = users.saveAndFlush(new AppUser(username, encoder.encode(request.password())));
            log.info("Registered user id={}", user.getId());
            return new UserResponse(user.getId(), user.getUsername());
        } catch (DataIntegrityViolationException ex) {
            // Protect against concurrent registrations after the existence check.
            throw new ApiException(HttpStatus.CONFLICT, "Username already exists");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) {
        AppUser user = users.findByUsername(normalize(username))
                .orElseThrow(() -> new UsernameNotFoundException("Invalid credentials"));
        return User.withUsername(user.getUsername()).password(user.getPasswordHash()).roles("USER").build();
    }

    private String normalize(String username) {
        return username.trim().toLowerCase(Locale.ROOT);
    }
}
