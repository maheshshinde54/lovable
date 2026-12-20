package com.distributed.lovable.workspace_service.dto.project;


import com.distributed_lovable.common_lib.enums.ProjectRole;

import java.time.Instant;

public record ProjectSummeryResponse(Long id,
                                     String name,
                                     Instant createdAt,
                                     Instant updatedAt,
                                     ProjectRole role) {
}
