package com.ranjan.docuquery.controller;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import com.ranjan.docuquery.entity.UploadedFile;
import com.ranjan.docuquery.service.KnowledgeBaseService;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/knowledge-base")
@RequiredArgsConstructor
public class KnowledgeBaseController {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeBaseController.class);
    private final KnowledgeBaseService knowledgeBaseService;

    @PostMapping("/upload")
    public ResponseEntity<Map<String, String>> addBasicTraining(@RequestParam("file") MultipartFile file) {
        if (file == null || file.isEmpty()) {
            log.warn("Ingestion attempt rejected: Multipart file payload is empty or invalid.");
            return ResponseEntity.badRequest().body(Map.of("error", "Uploaded file payload cannot be empty."));
        }

        log.info("API execution: Ingesting binary document stream asset name: {}", file.getOriginalFilename());
        knowledgeBaseService.addDocuments(file.getResource());
        return ResponseEntity.ok(Map.of("message", "PDF source processed, split and vectorized."));
    }

    @GetMapping("/files")
    public ResponseEntity<List<UploadedFile>> getAllFiles() {
        log.info("API execution: Querying knowledge ledger records from vector database index maps.");
        return ResponseEntity.ok(knowledgeBaseService.getAllFiles());
    }

    @DeleteMapping("/purge")
    public ResponseEntity<Map<String, String>> deleteFile(@RequestParam("docId") String docId) {
        log.warn("API destructive execution: Dropping vector chunk segments matching entity target reference: {}", docId);
        knowledgeBaseService.deleteDocuments(docId);
        return ResponseEntity.ok(Map.of("message", "Document successfully deleted."));
    }
}