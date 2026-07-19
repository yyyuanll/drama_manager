package com.dmstore.service.impl;

import com.dmstore.dto.request.LoginRequest;
import com.dmstore.dto.request.RegisterRequest;
import com.dmstore.dto.response.LoginResponse;
import com.dmstore.entity.SysUser;
import com.dmstore.exception.BusinessException;
import com.dmstore.exception.ErrorCode;
import com.dmstore.mapper.SysUserMapper;
import com.dmstore.service.AuthService;
import com.dmstore.util.JwtUtil;
import com.dmstore.util.SnowflakeIdUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final SysUserMapper sysUserMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final SnowflakeIdUtil snowflakeIdUtil;

    @Override
    @Transactional
    public LoginResponse login(LoginRequest request) {
        log.info("Login: using native SQL selectByUsername");
        SysUser user = sysUserMapper.selectByUsername(request.getUsername());
        if (user == null) {
            log.warn("Login failed: user not found, username={}", request.getUsername());
            throw new BusinessException(ErrorCode.USERNAME_OR_PASSWORD_ERROR);
        }
        log.info("Login: found user id={}, storedPwdLen={}", user.getUserId(), user.getPassword().length());
        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            log.warn("Login failed: password mismatch for user={}", request.getUsername());
            throw new BusinessException(ErrorCode.USERNAME_OR_PASSWORD_ERROR);
        }
        if (user.getStatus() != 1) {
            throw new BusinessException(ErrorCode.USER_DISABLED);
        }
        String token = jwtUtil.generateToken(user.getUserId(), user.getUsername());
        user.setLastLoginAt(LocalDateTime.now());
        sysUserMapper.updateById(user);
        return new LoginResponse(token, user.getUserId(), user.getUsername(),
                user.getRealName(), user.getRole());
    }

    @Override
    @Transactional
    public LoginResponse register(RegisterRequest request) {
        SysUser existing = sysUserMapper.selectByUsername(request.getUsername());
        if (existing != null) {
            throw new BusinessException(ErrorCode.USERNAME_ALREADY_EXISTS);
        }
        SysUser user = new SysUser();
        user.setUserId(snowflakeIdUtil.nextId());
        user.setUsername(request.getUsername());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRealName(request.getRealName() != null ? request.getRealName() : request.getUsername());
        user.setPhone(request.getPhone());
        user.setStoreId(request.getStoreId() != null ? request.getStoreId() : 1L);
        user.setRole(2);
        user.setStatus(1);
        user.setDeleted(0);
        sysUserMapper.insert(user);
        String token = jwtUtil.generateToken(user.getUserId(), user.getUsername());
        return new LoginResponse(token, user.getUserId(), user.getUsername(),
                user.getRealName(), user.getRole());
    }
}
