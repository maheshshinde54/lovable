package com.distributed.lovable.account_service.mapper;

import com.distributed.lovable.account_service.dto.auth.SignupRequest;
import com.distributed.lovable.account_service.dto.auth.UserProfileResponse;
import com.distributed.lovable.account_service.entity.User;
import com.distributed_lovable.common_lib.dto.UserDto;
import com.distributed_lovable.common_lib.security.JwtUserPrincipal;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface UserMapper {

    User toEntity(SignupRequest signupRequest);

    @Mapping(source = "username", target = "name")
    UserProfileResponse toUserProfileResponse(JwtUserPrincipal user);

    @Mapping(source = "id", target = "userId")
    @Mapping(source = "name", target = "name")
    @Mapping(source = "username", target = "userName")
    UserProfileResponse toUserProfileResponse(User user);

    UserDto toUserDto(User user);
}
