package com.distributed.lovable.intelligence_service.dto.chat;

import com.distributed_lovable.common_lib.enums.MessageRole;
import lombok.Builder;

import java.time.Instant;
import java.util.List;

@Builder
public record ChatResponse(
        Long id,
        MessageRole role,       //USER , Assistant
        List<ChatEventResponse> events,
        String content,
        Integer tokensUsed,
        Instant createdAt) {


}
