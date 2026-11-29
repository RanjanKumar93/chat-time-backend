package com.ranjan.docuquery.service.ai;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.ChatMemoryRepository;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.ai.rag.generation.augmentation.ContextualQueryAugmenter;
import org.springframework.ai.rag.retrieval.search.VectorStoreDocumentRetriever;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

import java.util.List;
import java.util.stream.Collectors;

@Component
public class SpringAiChatEngine implements AiChatEngine {

    private static final Logger log = LoggerFactory.getLogger(SpringAiChatEngine.class);

    private final VectorStore vectorStore;
    private final ChatModel chatModel;
    private final ChatMemoryRepository chatMemoryRepository;

    @Value("classpath:/prompts/rag-system-message.st")
    private Resource ragSystemResource;

    @Value("classpath:/prompts/conversation-title-system-message.st")
    private Resource conversationTitleSystemResource;

    public SpringAiChatEngine(VectorStore vectorStore, ChatModel chatModel, ChatMemoryRepository chatMemoryRepository) {
        this.vectorStore = vectorStore;
        this.chatModel = chatModel;
        this.chatMemoryRepository = chatMemoryRepository;
    }

    @Override
    public Flux<String> streamAnswer(String conversationId, String userQuery) {
        log.info("Opening vector-grounded stream channel context for thread: {}", conversationId);

        RetrievalAugmentationAdvisor retrievalAugmentationAdvisor = RetrievalAugmentationAdvisor.builder()
                .documentRetriever(VectorStoreDocumentRetriever.builder().similarityThreshold(0.50).vectorStore(vectorStore).build())
                .queryAugmenter(ContextualQueryAugmenter.builder().allowEmptyContext(true).build())
                .build();

        ChatMemory chatMemory = MessageWindowChatMemory.builder()
                .chatMemoryRepository(chatMemoryRepository)
                .maxMessages(10)
                .build();

        MessageChatMemoryAdvisor chatMemoryAdvisor = MessageChatMemoryAdvisor.builder(chatMemory).build();

        ChatClient chatClient = ChatClient.builder(chatModel)
                .defaultAdvisors(chatMemoryAdvisor, retrievalAugmentationAdvisor)
                .defaultSystem(ragSystemResource)
                .build();

        return chatClient.prompt()
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, conversationId))
                .user(userQuery)
                .stream()
                .content()
                .doOnError(err -> log.error("Reactive stream execution error encountered on thread: {}", conversationId, err));
    }

    @Override
    public String generateTitle(List<Message> messages) {
        String conversation = messages.stream()
                .map(m -> m.getMessageType().getValue() + ": " + m.getText())
                .collect(Collectors.joining("\n"));

        log.debug("Offloading blocking summary call to isolated boundedElastic execution threads.");

        try {
            // FIXES EXHAUSTION & NULL WARNINGS: Safely offloads the blocking call and handles null check
            String title = reactor.core.publisher.Mono.fromCallable(() ->
                            ChatClient.builder(chatModel).build()
                                    .prompt()
                                    .system(conversationTitleSystemResource)
                                    .user("Conversation: " + conversation)
                                    .call()
                                    .content()
                    )
                    .subscribeOn(Schedulers.boundedElastic())
                    .block();

            return (title != null && !title.isBlank()) ? title : "New Chat Session";
        } catch (Exception e) {
            log.warn("Model failed to compute thread title summary context. Falling back to safe baseline.", e);
            return "New Chat Session";
        }
    }
}