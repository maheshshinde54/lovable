package com.distributed.lovable.account_service.dto.auth;

public record AuthResponse(String token,
                           UserProfileResponse user) {


}
