package com.ranjan.docuquery.service.ai;

import org.springframework.ai.chat.messages.Message;
import reactor.core.publisher.Flux;
import java.util.List;

/**
 * Decoupled blueprint managing multi-threaded streaming vector lookups and title computation.
 */
public interface AiChatEngine {

    /**
     * Emits a reactive chunk stream directly from the model interface framework.
     */
    Flux<String> streamAnswer(String conversationId, String userQuery);

    /**
     * Asynchronously calculates summary tags from text logs without locking Tomcat threads.
     */
    String generateTitle(List<Message> messages);
}