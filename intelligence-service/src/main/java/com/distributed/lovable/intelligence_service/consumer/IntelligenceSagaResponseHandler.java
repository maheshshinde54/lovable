package com.distributed.lovable.intelligence_service.consumer;

import com.distributed.lovable.intelligence_service.repository.ChatEventRepository;
import com.distributed_lovable.common_lib.enums.ChatEventStatus;
import com.distributed_lovable.common_lib.event.FileStoreResponseEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
@RequiredArgsConstructor
public class IntelligenceSagaResponseHandler {

    private final ChatEventRepository chatEventRepository;

    @Transactional
    @KafkaListener(topics = "file-store-responses", groupId = "intelligence-group")
    public void handleSagaResponse(FileStoreResponseEvent responseEvent) {
        chatEventRepository.findBySagaId(responseEvent.sagaId())
                           .ifPresentOrElse(chatEvent ->
                           {
                               if (!ChatEventStatus.PENDING.equals(chatEvent.getStatus())) {
                                   log.info("Response for saga {} is already handled. Skipping. ", responseEvent.sagaId());
                                   return;
                               }
                               if (responseEvent.success()) {
                                   chatEvent.setStatus(ChatEventStatus.CONFIRMED);
                                   log.info("Saga {} CONFIRMED ", responseEvent.sagaId());
                               } else {
                                   log.warn("Saga {} failed. Marking event FAILED.", responseEvent.sagaId());
                                   chatEvent.setStatus(ChatEventStatus.FAILED);
                               }
                           }, () -> log.warn("No ChatEvent found for sagaId={}; possible out-of-order or duplicate response.", responseEvent.sagaId()));
    }
}
