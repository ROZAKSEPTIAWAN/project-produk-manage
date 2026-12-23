package com.example.productmanagement.controller;

import com.example.productmanagement.dto.UserResponse;
import com.example.productmanagement.exception.ApiException;
import com.example.productmanagement.exception.ApiExceptionHandler;
import com.example.productmanagement.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthControllerTest {

    private UserService userService;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        userService = mock(UserService.class);
        mvc = MockMvcBuilders.standaloneSetup(new AuthController(userService))
                .setControllerAdvice(new ApiExceptionHandler())
                .build();
    }

    @Test
    void registersAccount() throws Exception {
        when(userService.register(any())).thenReturn(new UserResponse(1L, "alex"));
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"alex\",\"password\":\"test-password\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("alex"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void rejectsWeakPassword() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"alex\",\"password\":\"bad\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.password").exists());
        verifyNoInteractions(userService);
    }

    @Test
    void duplicateUsernameReturnsConflict() throws Exception {
        when(userService.register(any())).thenThrow(new ApiException(HttpStatus.CONFLICT, "Username already exists"));
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"alex\",\"password\":\"test-password\"}"))
                .andExpect(status().isConflict());
    }
}
