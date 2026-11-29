package com.ranjan.docuquery.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ranjan.docuquery.entity.UploadedFile;
import com.ranjan.docuquery.repository.UploadedFileRepository;
import com.ranjan.docuquery.util.DocumentUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class KnowledgeBaseService {

    private final VectorStore vectorStore;
    private final ChatModel chatModel;
    private final UploadedFileRepository uploadedFileRepository;

    @Transactional
    public void addDocuments(Resource resource) {
        String filename = resource.getFilename();
        String docId = UUID.randomUUID().toString();

        log.info("Processing PDF upload: {} (Target System Doc ID: {})", filename, docId);
        List<Document> documents = DocumentUtils.getDocsFromPdf(resource, chatModel, docId, filename);

        log.info("Ingesting {} processed split document vector embeddings...", documents.size());

        // Vector DB store operation
        vectorStore.add(documents);

        // Relational DB metadata tracking statement
        UploadedFile uploadedFile = UploadedFile.builder()
                .fileName(filename)
                .docId(docId)
                .uploadedAt(LocalDateTime.now())
                .build();

        uploadedFileRepository.save(uploadedFile);
        log.info("Successfully cataloged document metadata for: {}", filename);
    }

    @Transactional(readOnly = true)
    public List<UploadedFile> getAllFiles() {
        log.debug("Fetching raw historical data file index listings...");
        return uploadedFileRepository.findAll();
    }

    @Transactional
    public void deleteDocuments(String docId) {
        log.warn("Initiating absolute deletion sequence for structural document target reference: {}", docId);

        // 1. Purge from Vector Search Engine
        vectorStore.delete(new Filter.Expression(Filter.ExpressionType.EQ,
                new Filter.Key("docId"), new Filter.Value(docId)));
        log.info("Purged docId {} vector blocks from VectorStore.", docId);

        // 2. FIXED: Uses the native framework deleteById method, matching the clean repository design
        uploadedFileRepository.deleteById(docId);
        log.info("Purged docId {} metadata from database catalog.", docId);
    }
}