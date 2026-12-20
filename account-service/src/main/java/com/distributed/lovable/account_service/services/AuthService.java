package com.distributed.lovable.account_service.services;


import com.distributed.lovable.account_service.dto.auth.AuthResponse;
import com.distributed.lovable.account_service.dto.auth.LoginRequest;
import com.distributed.lovable.account_service.dto.auth.SignupRequest;

public interface AuthService {
    AuthResponse signup(SignupRequest request);

    AuthResponse login(LoginRequest request);
}
