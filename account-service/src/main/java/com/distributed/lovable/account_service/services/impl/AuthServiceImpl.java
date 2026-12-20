package com.distributed.lovable.account_service.services.impl;


import com.distributed.lovable.account_service.dto.auth.AuthResponse;
import com.distributed.lovable.account_service.dto.auth.LoginRequest;
import com.distributed.lovable.account_service.dto.auth.SignupRequest;
import com.distributed.lovable.account_service.entity.User;
import com.distributed.lovable.account_service.mapper.UserMapper;
import com.distributed.lovable.account_service.repository.UserRepository;
import com.distributed.lovable.account_service.services.AuthService;
import com.distributed_lovable.common_lib.error.BadRequestException;
import com.distributed_lovable.common_lib.security.AuthUtil;
import com.distributed_lovable.common_lib.security.JwtUserPrincipal;
import jakarta.transaction.Transactional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.ArrayList;

@Slf4j
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Transactional
public class AuthServiceImpl implements AuthService {

    UserRepository userRepository;
    UserMapper userMapper;
    PasswordEncoder passwordEncoder;
    AuthUtil authUtil;
    AuthenticationManager authenticationManager;

    @Override
    public AuthResponse signup(SignupRequest request) {
        userRepository.findByUserName(request.userName())
                      .ifPresent(user -> {
                          throw new BadRequestException("User already exist with userName " + request.userName());
                      });
        User user = userMapper.toEntity(request);
        user.setPassword(passwordEncoder.encode(request.password()));
        user = userRepository.save(user);

        JwtUserPrincipal jwtUserPrincipal = new JwtUserPrincipal(user.getId(), user.getName(), user.getUsername(), null, new ArrayList<>());


        String token = authUtil.generateAccessToken(jwtUserPrincipal);


        return new AuthResponse(token, userMapper.toUserProfileResponse(jwtUserPrincipal));
    }

    @Override
    public AuthResponse login(LoginRequest request) {
        log.info("AuthServiceImpl.login called for username={}", request.userName());
        Authentication authentication = authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(request.userName(), request.password()));
        JwtUserPrincipal JwtUserPrincipal = (JwtUserPrincipal) authentication.getPrincipal();
        String token = authUtil.generateAccessToken(JwtUserPrincipal);
        log.info("AuthServiceImpl.login succeeded for username={}", JwtUserPrincipal.getUsername());
        return new AuthResponse(token, userMapper.toUserProfileResponse(JwtUserPrincipal));
    }

    //Internal method


}
