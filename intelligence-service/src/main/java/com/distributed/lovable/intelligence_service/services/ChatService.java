package com.distributed.lovable.intelligence_service.services;


import com.distributed.lovable.intelligence_service.dto.chat.ChatResponse;

import java.util.List;

public interface ChatService {


    List<ChatResponse> getProjectChatHistory(Long projectId);
}
