package com.distributed.lovable.intelligence_service.services;

public interface UsageService {
    void recordTokenUsage(Long userId, int actualTokens);

    void checkDailyTokenUsage();
}

