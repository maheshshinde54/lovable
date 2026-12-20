package com.distributed.lovable.account_service.services.impl;

import com.distributed.lovable.account_service.dto.auth.UserProfileResponse;
import com.distributed.lovable.account_service.entity.User;
import com.distributed.lovable.account_service.mapper.UserMapper;
import com.distributed.lovable.account_service.repository.UserRepository;
import com.distributed_lovable.common_lib.error.ResourceNotFoundException;
import com.distributed_lovable.common_lib.security.JwtUserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;

@RequiredArgsConstructor
@Service
public class UserService implements UserDetailsService {

    private final UserRepository userRepository;
    private final UserMapper userMapper;



    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        User user = userRepository.findByUserName(username)
                                  .orElseThrow(() -> new UsernameNotFoundException("User not found : " + username));
        return new JwtUserPrincipal(
                user.getId(),
                user.getName(),
                user.getUsername(),
                user.getPassword(),
                new ArrayList<>());

    }

    public UserProfileResponse getProfile(Long userId) {
        User user = userRepository.findById(userId)
                                  .orElseThrow(() -> new ResourceNotFoundException("User", userId.toString()));

        return userMapper.toUserProfileResponse(user);
    }
}
