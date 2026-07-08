package com.dmstore.service;

import com.dmstore.dto.request.LoginRequest;
import com.dmstore.dto.request.RegisterRequest;
import com.dmstore.dto.response.LoginResponse;

public interface AuthService {
    LoginResponse login(LoginRequest request);
    LoginResponse register(RegisterRequest request);
}
