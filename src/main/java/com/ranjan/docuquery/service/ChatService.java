package com.ranjan.docuquery.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.memory.ChatMemoryRepository;
import org.springframework.ai.chat.messages.Message;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import com.ranjan.docuquery.dto.ConversationHistoryDto;
import com.ranjan.docuquery.dto.ConversationTitleDto;
import com.ranjan.docuquery.service.ai.AiChatEngine;

import reactor.core.publisher.Flux;

import java.util.*;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ChatService {

    private static final Logger log = LoggerFactory.getLogger(ChatService.class);

    private final ChatMemoryRepository chatMemoryRepository;
    private final AiChatEngine aiChatEngine;

    // FIXES THREAD SAFETY: Replaces unsafe TreeMap with a thread-safe concurrent sorted map variant
    private final ConcurrentSkipListMap<String, ConversationTitleDto> conversationTitleCache = new ConcurrentSkipListMap<>();

    public String startConversation() {
        String conversationId = UUID.randomUUID().toString();
        log.info("Generating new isolated dialogue memory context workspace: {}", conversationId);
        chatMemoryRepository.saveAll(conversationId, new ArrayList<>());
        return conversationId;
    }

    public Flux<String> retrieveAnswer(String conversationId, String userQuery) {
        if (!StringUtils.hasText(userQuery)) {
            log.warn("Rejected streaming request: User query string is empty or blank for session {}", conversationId);
            return Flux.error(new IllegalArgumentException("User query cannot be empty or blank."));
        }

        log.info("Routing query to AI engine stream pipeline for session: {}", conversationId);
        return aiChatEngine.streamAnswer(conversationId, userQuery);
    }

    public List<ConversationHistoryDto> getConversationHistory(String conversationId) {
        log.debug("Retrieving message logs for session tracking key: {}", conversationId);
        List<Message> messages = chatMemoryRepository.findByConversationId(conversationId);

        return messages.stream()
                .map(msg -> new ConversationHistoryDto(msg.getMessageType().getValue(), msg.getText()))
                .collect(Collectors.toList());
    }

    public List<ConversationTitleDto> getConversationIdsWithTitle() {
        log.debug("Synchronizing database session logs with sidebar cache index mappings...");
        List<String> conversationIds = chatMemoryRepository.findConversationIds();

        if (CollectionUtils.isEmpty(conversationIds)) {
            return new ArrayList<>();
        }

        conversationIds.forEach(id -> {
            ConversationTitleDto cachedDto = conversationTitleCache.get(id);

            if (cachedDto == null || cachedDto.title() == null || cachedDto.title().equalsIgnoreCase("New Chat")) {
                List<Message> history = chatMemoryRepository.findByConversationId(id);
                String title = CollectionUtils.isEmpty(history) ? "New Chat" : aiChatEngine.generateTitle(history);
                conversationTitleCache.put(id, new ConversationTitleDto(id, title));
            }
        });

        List<ConversationTitleDto> titles = new ArrayList<>(conversationTitleCache.values());
        Collections.reverse(titles);
        return titles;
    }

    public void deleteConversation(String conversationId) {
        log.warn("Executing absolute memory purge for conversation identifier target: {}", conversationId);
        chatMemoryRepository.deleteByConversationId(conversationId);
        conversationTitleCache.remove(conversationId);
    }
}