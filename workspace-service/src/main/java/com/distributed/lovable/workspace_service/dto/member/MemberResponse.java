package com.distributed.lovable.workspace_service.dto.member;


import com.distributed_lovable.common_lib.enums.ProjectRole;

import java.time.Instant;

public record MemberResponse(Long userId,
                             String userName,
                             String name,
                             ProjectRole projectRole,
                             Instant invitedAt) {
}
