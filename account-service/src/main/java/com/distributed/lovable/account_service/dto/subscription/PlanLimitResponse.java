package com.distributed.lovable.account_service.dto.subscription;

public record PlanLimitResponse(String planName,
                                Integer maxTokenPerDay,
                                Integer maxProjects,
                                Boolean unlimitedAi) {
}
