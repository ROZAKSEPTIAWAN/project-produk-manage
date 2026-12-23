package com.example.productmanagement.controller;

import com.example.productmanagement.dto.UserResponse;
import com.example.productmanagement.exception.ApiException;
import com.example.productmanagement.exception.ApiExceptionHandler;
import com.example.productmanagement.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AuthControllerTest {
    private UserService users;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        users = mock(UserService.class);
        mvc = MockMvcBuilders.standaloneSetup(new AuthController(users))
                .setControllerAdvice(new ApiExceptionHandler()).build();
    }

    @Test
    void registersAccount() throws Exception {
        when(users.register(any())).thenReturn(new UserResponse(1L, "alex"));
        mvc.perform(post("/api/auth/register").contentType("application/json")
                        .content("{\"username\":\"alex\",\"password\":\"test-password\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.username").value("alex"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void rejectsWeakPassword() throws Exception {
        mvc.perform(post("/api/auth/register").contentType("application/json")
                        .content("{\"username\":\"alex\",\"password\":\"bad\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.password").exists());
        verifyNoInteractions(users);
    }

    @Test
    void duplicateUsernameReturnsConflict() throws Exception {
        when(users.register(any())).thenThrow(new ApiException(HttpStatus.CONFLICT, "Username already exists"));
        mvc.perform(post("/api/auth/register").contentType("application/json")
                        .content("{\"username\":\"alex\",\"password\":\"test-password\"}"))
                .andExpect(status().isConflict());
    }
}
