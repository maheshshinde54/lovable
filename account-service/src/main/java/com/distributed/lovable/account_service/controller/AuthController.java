package com.distributed.lovable.account_service.controller;

import com.distributed.lovable.account_service.dto.auth.AuthResponse;
import com.distributed.lovable.account_service.dto.auth.LoginRequest;
import com.distributed.lovable.account_service.dto.auth.SignupRequest;
import com.distributed.lovable.account_service.dto.auth.UserProfileResponse;
import com.distributed.lovable.account_service.services.AuthService;
import com.distributed.lovable.account_service.services.impl.UserService;
import com.distributed_lovable.common_lib.security.AuthUtil;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/auth")
@FieldDefaults(makeFinal = true, level = AccessLevel.PRIVATE)
public class AuthController {
    AuthService authService;
    AuthUtil authUtil;
    UserService userService;

    @PostMapping("/signup")
    public ResponseEntity<AuthResponse> signup(@RequestBody SignupRequest request) {
        log.info("AuthController.signup called");
        log.debug("SignupRequest payload: {}", request);
        AuthResponse response = authService.signup(request);
        log.info("AuthController.signup completed for user={}", response.user()
                                                                        .userName());
        return ResponseEntity.ok(response);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@RequestBody LoginRequest request) {
        log.info("AuthController.login called");
        log.debug("LoginRequest payload: {}", request);
        AuthResponse response = authService.login(request);
        log.info("AuthController.login completed for user={}", request.userName());
        return ResponseEntity.ok(response);
    }

    @GetMapping("/me")
    public ResponseEntity<UserProfileResponse> getProfile() {
        log.info("AuthController.getProfile called");
        Long userId = authUtil.getCurrentUserId();
        UserProfileResponse response = userService.getProfile(userId);
        return ResponseEntity.ok(response);
    }
}
