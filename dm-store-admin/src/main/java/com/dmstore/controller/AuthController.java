package com.dmstore.controller;

import com.dmstore.dto.request.LoginRequest;
import com.dmstore.dto.request.RegisterRequest;
import com.dmstore.dto.response.ApiResult;
import com.dmstore.dto.response.LoginResponse;
import com.dmstore.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public ApiResult<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResult.success(authService.login(request));
    }

    @PostMapping("/register")
    public ApiResult<LoginResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ApiResult.success(authService.register(request));
    }

    @GetMapping("/health")
    public ApiResult<String> health() {
        return ApiResult.success("ok");
    }
}
