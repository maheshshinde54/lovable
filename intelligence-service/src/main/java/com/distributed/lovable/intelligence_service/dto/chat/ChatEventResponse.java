package com.distributed.lovable.intelligence_service.dto.chat;


import com.distributed_lovable.common_lib.enums.ChatEventType;

public record ChatEventResponse(Long id, Integer sequenceOrder, String content, String filePath,
                                ChatEventType chatEventType, String metadata) {
}
