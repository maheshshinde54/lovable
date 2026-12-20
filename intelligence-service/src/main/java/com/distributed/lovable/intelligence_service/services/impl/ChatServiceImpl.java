package com.distributed.lovable.intelligence_service.services.impl;

import com.distributed.lovable.intelligence_service.dto.chat.ChatResponse;
import com.distributed.lovable.intelligence_service.entity.ChatMessage;
import com.distributed.lovable.intelligence_service.entity.ChatSession;
import com.distributed.lovable.intelligence_service.entity.ChatSessionId;
import com.distributed.lovable.intelligence_service.mapper.ChatMapper;
import com.distributed.lovable.intelligence_service.repository.ChatMessageRepository;
import com.distributed.lovable.intelligence_service.repository.ChatSessionRepository;

import com.distributed.lovable.intelligence_service.services.ChatService;
import com.distributed_lovable.common_lib.security.AuthUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class ChatServiceImpl implements ChatService {


    private final ChatMessageRepository chatMessageRepository;
    private final AuthUtil authUtil;
    private final ChatSessionRepository chatSessionRepository;
    private final ChatMapper chatMapper;


    @Override
    public List<ChatResponse> getProjectChatHistory(Long projectId) {
        Long userId = authUtil.getCurrentUserId();

        ChatSession chatSession = chatSessionRepository.getReferenceById(new ChatSessionId(projectId, userId));

        List<ChatMessage> chatMessageList = chatMessageRepository.findByChatSession(chatSession);
        return chatMapper.fromListOfChatMessage(chatMessageList);
    }
}
