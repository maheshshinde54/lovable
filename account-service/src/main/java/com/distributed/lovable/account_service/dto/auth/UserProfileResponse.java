package com.distributed.lovable.account_service.dto.auth;

public record UserProfileResponse(Long userId,
                                  String name,
                                  String userName) {

}
