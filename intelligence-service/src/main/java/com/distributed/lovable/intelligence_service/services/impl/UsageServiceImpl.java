package com.distributed.lovable.intelligence_service.services.impl;

import com.distributed.lovable.intelligence_service.client.AccountClient;
import com.distributed.lovable.intelligence_service.entity.UsageLog;
import com.distributed.lovable.intelligence_service.repository.UsageLogRepository;
import com.distributed.lovable.intelligence_service.services.UsageService;
import com.distributed_lovable.common_lib.dto.PlanDto;
import com.distributed_lovable.common_lib.security.AuthUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;

@Slf4j
@Service
@RequiredArgsConstructor
public class UsageServiceImpl implements UsageService {

    private final UsageLogRepository usageLogRepository;
    private final AuthUtil authUtil;
    private final AccountClient accountClient;


    @Override
    public void recordTokenUsage(Long userId, int actualTokens) {
        LocalDate today = LocalDate.now();

        UsageLog todayLog = usageLogRepository.findByUserIdAndDate(userId, today)
                                              .orElseGet(() -> createNewDailyLog(userId, today));
        todayLog.setTokensUsed(todayLog.getTokensUsed() + actualTokens);
        usageLogRepository.save(todayLog);

    }

    @Override
    public void checkDailyTokenUsage() {

        Long userId = authUtil.getCurrentUserId();
        PlanDto plan = accountClient.getCurrentSubscribedPlanByUser();
        if (plan == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No active subscription plan found");
        }

        LocalDate today = LocalDate.now();

        UsageLog todayLog = usageLogRepository.findByUserIdAndDate(userId, today)
                                              .orElseGet(() -> createNewDailyLog(userId, today));

        if (Boolean.TRUE.equals(plan.unlimitedAi())) return;

        int currentUsage = todayLog.getTokensUsed() != null ? todayLog.getTokensUsed() : 0;
        int limit = plan.maxTokensPerDay() != null ? plan.maxTokensPerDay() : 0;
        if (currentUsage >= limit) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Daily limit reached, upgrade now");
        }


    }

    private UsageLog createNewDailyLog(Long userId, LocalDate date) {
        UsageLog newLog = UsageLog.builder()
                                  .userId(userId)
                                  .date(date)
                                  .tokensUsed(0)
                                  .build();
        return usageLogRepository.save(newLog);
    }
}
