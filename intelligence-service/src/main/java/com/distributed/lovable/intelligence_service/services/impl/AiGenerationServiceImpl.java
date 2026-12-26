package com.distributed.lovable.intelligence_service.services.impl;


import com.distributed.lovable.intelligence_service.client.WorkspaceClient;
import com.distributed.lovable.intelligence_service.dto.chat.StreamResponse;
import com.distributed.lovable.intelligence_service.entity.ChatEvent;
import com.distributed.lovable.intelligence_service.entity.ChatMessage;
import com.distributed.lovable.intelligence_service.entity.ChatSession;
import com.distributed.lovable.intelligence_service.entity.ChatSessionId;
import com.distributed.lovable.intelligence_service.llm.PromptUtils;
import com.distributed.lovable.intelligence_service.llm.advisors.FileTreeContextAdvisor;
import com.distributed.lovable.intelligence_service.llm.tools.CodeGenerationTools;
import com.distributed.lovable.intelligence_service.llm.tools.LlmResponseParser;
import com.distributed.lovable.intelligence_service.repository.ChatEventRepository;
import com.distributed.lovable.intelligence_service.repository.ChatMessageRepository;
import com.distributed.lovable.intelligence_service.repository.ChatSessionRepository;
import com.distributed.lovable.intelligence_service.services.AiGenerationService;
import com.distributed.lovable.intelligence_service.services.UsageService;
import com.distributed_lovable.common_lib.enums.ChatEventStatus;
import com.distributed_lovable.common_lib.enums.ChatEventType;
import com.distributed_lovable.common_lib.enums.MessageRole;
import com.distributed_lovable.common_lib.event.FileStoreRequestEvent;
import com.distributed_lovable.common_lib.security.AuthUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Slf4j
public class AiGenerationServiceImpl implements AiGenerationService {

    private static final Pattern FILE_TAG_PATTERN = Pattern.compile("<file path=\"([^\"]+)\">(.*?)</file>", Pattern.DOTALL);

    private final ChatClient chatClient;
    private final AuthUtil authUtil;
    private final FileTreeContextAdvisor fileTreeContextAdvisor;
    private final ChatSessionRepository chatSessionRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final LlmResponseParser llmResponseParser;
    private final ChatEventRepository chatEventRepository;
    private final UsageService usageService;
    private final WorkspaceClient workspaceClient;
    private final KafkaTemplate<String, Object> kafkaTemplate;


    @PreAuthorize("@security.canEditProject(#projectId)")
    @Override
    public Flux<StreamResponse> streamResponse(String userMessage, Long projectId) {


        usageService.checkDailyTokenUsage();

        Long userId = authUtil.getCurrentUserId();

        ChatSession chatSession = createChatSessionIfNotExist(projectId, userId);
        Map<String, Object> advisorParams = Map.of("userId", userId, "projectId", projectId);
        StringBuilder fullResponseBuffer = new StringBuilder();
        CodeGenerationTools codeGenerationTools = new CodeGenerationTools(projectId, workspaceClient);

        AtomicReference<Long> startTime = new AtomicReference<>(System.currentTimeMillis());
        AtomicReference<Long> endTime = new AtomicReference<>(0L);
        AtomicReference<Usage> usageRef = new AtomicReference<>();

        return chatClient.prompt()
                         .system(PromptUtils.CODE_GENERATION_SYSTEM_PROMPT)
                         .user(userMessage)
                         .tools(codeGenerationTools)
                         .advisors(advisorSpec -> {
                             advisorSpec.params(advisorParams);
                             advisorSpec.advisors(fileTreeContextAdvisor);
                         })
                         .stream()
                         .chatResponse()
                         .doOnNext(response -> {
                             String content = response.getResult()
                                                      .getOutput()
                                                      .getText();

                             if (content != null && !content.isEmpty() && endTime.get() == 0) {
                                 //First non-empty chunk received
                                 endTime.set(System.currentTimeMillis());
                             }
                             if (response.getMetadata()
                                         .getUsage() != null) {
                                 usageRef.set(response.getMetadata()
                                                      .getUsage());


                             }
                             if (content != null) {
                                 fullResponseBuffer.append(content);
                             }

                         })
                         .doOnComplete(() -> {
                             Schedulers.boundedElastic()
                                       .schedule(() -> {
                                           long end = endTime.get() > 0 ? endTime.get() : System.currentTimeMillis();
                                           long durationSeconds = Math.max(0, (end - startTime.get()) / 1000);
                                           finalizeChats(userMessage, chatSession, fullResponseBuffer.toString(), durationSeconds, usageRef.get(), userId);
                                       });
                         })
                         .doOnError(error -> log.error("Error during streaming for the project id {}", projectId))
                         .map(response -> {
                             String text = response.getResult()
                                                   .getOutput()
                                                   .getText();
                             return new StreamResponse(text != null ? text : "");
                         });
    }

    private void finalizeChats(String userMessage, ChatSession chatSession, String fullText, Long duration, Usage usage, Long userId) {
        Long projectId = chatSession.getId()
                                    .getProjectId();


        int promptTokens = usage != null ? usage.getPromptTokens() : 0;
        int completionTokens = usage != null ? usage.getCompletionTokens() : 0;
        if (usage != null) {
            int totalTokens = usage.getTotalTokens();
            usageService.recordTokenUsage(chatSession.getId()
                                                     .getUserId(), totalTokens);
        }
        chatMessageRepository.save(ChatMessage.builder()
                                              .chatSession(chatSession)
                                              .role(MessageRole.USER)
                                              .content(userMessage)
                                              .tokensUsed(promptTokens)
                                              .build());
        ChatMessage assistantChatMessage = ChatMessage.builder()
                                                      .content("Assistant Message")
                                                      .role(MessageRole.ASSISTANT)
                                                      .chatSession(chatSession)
                                                      .tokensUsed(completionTokens)
                                                      .build();

        assistantChatMessage = chatMessageRepository.save(assistantChatMessage);

        List<ChatEvent> chatEventList = llmResponseParser.parseChatEvents(fullText, assistantChatMessage);
        chatEventList.add(0, ChatEvent.builder()
                                      .chatEventType(ChatEventType.THOUGHT)
                                      .status(ChatEventStatus.CONFIRMED)
                                      .chatMessage(assistantChatMessage)
                                      .content("Thought for " + duration + "s")
                                      .sequenceOrder(0)
                                      .build());

        List<FileStoreRequestEvent> eventsToPublish = new ArrayList<>();

        chatEventList.stream()
                     .filter(e -> e.getChatEventType() == ChatEventType.FILE_EDIT)
                     .filter(e -> e.getFilePath() != null && !e.getFilePath()
                                                               .isBlank() && !e.getFilePath()
                                                                               .equals("..."))
                     .forEach(e -> {
                         String sagaId = UUID.randomUUID()
                                             .toString();
                         e.setSagaId(sagaId);
                         eventsToPublish.add(new FileStoreRequestEvent(projectId, sagaId, e.getFilePath(), e.getContent(), userId));
                     });

        // 1. Persist first so findBySagaId() finds the row when the response arrives
        chatEventRepository.saveAllAndFlush(chatEventList);

        // 2. Publish to Kafka only after the rows exist in PostgreSQL
        for (FileStoreRequestEvent event : eventsToPublish) {
            log.info("Storage request event sent for sagaId={}", event.sagaId());
            kafkaTemplate.send("file-storage-request-event", "project-" + projectId, event);
        }


    }


    private ChatSession createChatSessionIfNotExist(Long projectId, Long userId) {
        ChatSessionId chatSessionId = new ChatSessionId(projectId, userId);
        ChatSession chatSession = chatSessionRepository.findById(chatSessionId)
                                                       .orElse(null);

        if (chatSession == null) {

            chatSession = ChatSession.builder()
                                     .id(chatSessionId)
                                     .build();
            chatSession = chatSessionRepository.save(chatSession);
        }
        return chatSession;


    }
}
