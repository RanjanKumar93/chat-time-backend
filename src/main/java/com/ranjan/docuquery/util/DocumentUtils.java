package com.ranjan.docuquery.util;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.document.Document;
import org.springframework.ai.model.transformer.KeywordMetadataEnricher;
import org.springframework.ai.model.transformer.SummaryMetadataEnricher;
import org.springframework.ai.reader.tika.TikaDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.core.io.Resource;

import java.util.List;
import java.util.stream.Collectors;

public class DocumentUtils {

    private static final Logger log = LoggerFactory.getLogger(DocumentUtils.class);

    public static List<Document> getDocsFromPdf(Resource pdfResource,
                                                ChatModel chatModel,
                                                String docId,
                                                String fileName) {

        log.info("Starting clean RAG pipeline execution for: {}", fileName);

        // Step 1: Extract plain text from the binary PDF
        TikaDocumentReader tikaReader = new TikaDocumentReader(pdfResource);
        List<Document> rawDocs = tikaReader.read();

        // Step 2: Chunk the text using a clean standard token footprint
        List<Document> docsAfterSplitting = splitDocs(rawDocs);
        log.info("Document chunking complete. Total segments: {}", docsAfterSplitting.size());

        // Step 3: Attach relational identifiers (for database filtering)
        List<Document> docsWithMetaData = enrichMetaDataWithDocDetails(docId, fileName, docsAfterSplitting);

        // Step 4: Extract semantic tracking keywords via LLM
        List<Document> keyWordEnriched = enrichMetaDataWithKeyWords(chatModel, docsWithMetaData);

        // Step 5: Append context summaries via LLM
        // Safe from token crashes now because metadata mode is handled at the database layer!
        return enrichMetaDataWithSummaries(chatModel, keyWordEnriched);
    }

    private static List<Document> enrichMetaDataWithDocDetails(String docId, String fileName, List<Document> docsAfterSplitting) {
        return docsAfterSplitting.stream()
                .map(doc -> {
                    doc.getMetadata().put("docId", docId);
                    doc.getMetadata().put("source", fileName);
                    return doc;
                })
                .collect(Collectors.toList());
    }

    private static List<Document> enrichMetaDataWithSummaries(ChatModel chatModel, List<Document> keyWordEnriched) {
        try {
            return new SummaryMetadataEnricher(chatModel, List.of(SummaryMetadataEnricher.SummaryType.CURRENT))
                    .apply(keyWordEnriched);
        } catch (Exception e) {
            log.error("Summary enrichment step bypassed safely.", e);
            return keyWordEnriched;
        }
    }

    private static List<Document> enrichMetaDataWithKeyWords(ChatModel chatModel, List<Document> docsWithMetaData) {
        try {
            return KeywordMetadataEnricher.builder(chatModel)
                    .keywordCount(3)
                    .build()
                    .apply(docsWithMetaData);
        } catch (Exception e) {
            log.error("Keyword enrichment step bypassed safely.", e);
            return docsWithMetaData;
        }
    }

    private static List<Document> splitDocs(List<Document> rawDocs) {
        // Safe to keep this at a clean 400 now, capturing optimal semantic context per chunk
        return TokenTextSplitter.builder()
                .withChunkSize(400)
                .build()
                .apply(rawDocs);
    }
}