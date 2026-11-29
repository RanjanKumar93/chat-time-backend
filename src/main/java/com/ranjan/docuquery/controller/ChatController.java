package com.ranjan.docuquery.controller;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import com.ranjan.docuquery.dto.ConversationHistoryDto;
import com.ranjan.docuquery.dto.ConversationResponse;
import com.ranjan.docuquery.dto.ConversationTitleDto;
import com.ranjan.docuquery.service.ChatService;

import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/chat")
@RequiredArgsConstructor
public class ChatController {

    private static final Logger log = LoggerFactory.getLogger(ChatController.class);
    private final ChatService chatService;

    @PostMapping("/new")
    public ResponseEntity<ConversationResponse> createConversation() {
        log.info("API execution: Initializing new dialogue token identifier workspace context.");
        String id = chatService.startConversation();
        return ResponseEntity.ok(new ConversationResponse(id));
    }

    // UPDATED: produces = MediaType.TEXT_EVENT_STREAM_VALUE handles real-time chunking inside Tomcat
    @PostMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> chat(
            @RequestParam(required = false) String conversationId,
            @RequestParam String userQuery) {

        log.info("Incoming stream interaction request parsed for workspace context ID: {}", conversationId);

        String activeId = StringUtils.hasText(conversationId) ? conversationId : chatService.startConversation();
        return chatService.retrieveAnswer(activeId, userQuery);
    }

    @GetMapping("/history/{conversationId}")
    public ResponseEntity<List<ConversationHistoryDto>> getConversationHistory(@PathVariable String conversationId) {
        log.info("API execution: Synchronizing historical log lists for workspace thread target: {}", conversationId);
        return ResponseEntity.ok(chatService.getConversationHistory(conversationId));
    }

    @GetMapping("/sessions")
    public ResponseEntity<List<ConversationTitleDto>> getConversationIdsWithTitles() {
        log.info("API execution: Fetching dashboard session tracker summary summaries.");
        return ResponseEntity.ok(chatService.getConversationIdsWithTitle());
    }

    @DeleteMapping
    public ResponseEntity<Map<String, String>> deleteConversation(@RequestParam String conversationId) {
        log.warn("API destructive execution: Dropping database record rows targeting memory identity: {}", conversationId);
        chatService.deleteConversation(conversationId);
        return ResponseEntity.ok(Map.of("message", "Conversation successfully purged."));
    }
}