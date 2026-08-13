# Eatime (Chatime): Advanced RAG AI Chat Platform

## Project Overview

**Eatime** (internally configured as **chatime**) is an enterprise-grade Retrieval-Augmented Generation (RAG) chat application built with Spring Boot and Spring AI. It empowers users to upload PDF documents and converse with an AI model that bases its answers on the extracted, vectorized document context.

## Problem Statement

Standard Large Language Models (LLMs) lack knowledge of proprietary or highly specific documents and suffer from hallucination. **Eatime** solves this by implementing a localized RAG pipeline. It digests raw PDFs, splits them into semantic chunks, and stores them in a highly efficient vector database. During conversations, user queries are augmented with relevant document snippets, ensuring the AI responds strictly based on uploaded knowledge.

## Key Features

* **Intelligent Document Ingestion:** Uses Apache Tika to parse PDFs and splits them into clean 400-token chunks for optimal semantic context.

* **Dual AI Engine Routing:** Routes chat completions to a fast cloud provider (Groq/Llama-3.1) while keeping embedding generation entirely local via Docker/llama.cpp (embeddinggemma).

* **Reactive Streaming Responses:** Leverages Spring WebFlux/Project Reactor (`Flux<String>`) to stream AI responses back to the user in real-time using Server-Sent Events (SSE).

* **Conversational Memory:** Retains thread context using a `MessageWindowChatMemory` limited to the last 10 messages to prevent context window overflow.

* **Dynamic Chat Titling:** Automatically generates human-readable titles for chat sessions asynchronously without blocking main server threads.

* **Complete Data Lifecycle Management:** Full CRUD operations for document vectors and chat histories, ensuring data can be completely purged from both PostgreSQL and the vector index.

## Tech Stack

* **Language:** Java 21

* **Framework:** Spring Boot 3.x (WebMVC, Data JPA, Validation)

* **AI Integration:** Spring AI (OpenAI API compatibility layer)

* **Database:** PostgreSQL 16 with `pgvector` extension

* **Cloud Chat Model:** Groq API (`llama-3.1-8b-instant`)

* **Local Embedding Model:** llama.cpp (`embeddinggemma:300M-Q8_0` generating 768 dimensions)

* **Containerization:** Docker Compose for seamless database orchestration

## Architecture & Data Flow

### 1. Document Ingestion Flow (Knowledge Base)

1. Admin uploads a PDF.

2. `DocumentUtils` uses `TikaDocumentReader` to extract text.

3. `TokenTextSplitter` segments the text into 400-token chunks.

4. Chunks are enriched with metadata (`docId`, `source`).

5. The local `embeddinggemma` model creates 768-dimensional vectors.

6. Vectors are persisted to `pgvector` via `VectorStore`, while metadata is saved to standard PostgreSQL tables via JPA.

### 2. Chat Conversation Flow (RAG)

1. User submits a query to an active `conversationId`.

2. `RetrievalAugmentationAdvisor` performs a vector similarity search (Threshold: 0.50).

3. `MessageChatMemoryAdvisor` pulls the last 10 messages of conversational context.

4. The system prompt, memory, and retrieved vector documents are combined and sent to the Groq LLM.

5. The response is reactively chunked and streamed back to the client.

## Complete Project Structure

* **`com.ranjan.eatime.EatimeApplication`**: Main Spring Boot startup class.

* **`config.WebConfig`**: Handles CORS mappings (Allows `http://localhost:4200` with credentials).

* **`controller.*`**: Exposes REST endpoints (`ChatController`, `KnowledgeBaseController`).

* **`dto.*`**: Immutable records for data transfer (`ConversationHistoryDto`, `ConversationTitleDto`, `ConversationResponse`).

* **`entity.UploadedFile`**: JPA Entity mapping metadata to the `uploaded_files` table. Uses business-key equality logic to prevent Hibernate memory leaks.

* **`exception.GlobalExceptionHandler`**: `@RestControllerAdvice` intercepting validation errors, bad arguments, and general server exceptions to emit safe, sanitized JSON responses.

* **`repository.UploadedFileRepository`**: Standard Spring Data JPA repository.

* **`service.*`**:

    * `KnowledgeBaseService`: Orchestrates document ingestion and absolute deletion across both vector and relational stores.

    * `ChatService`: Manages chat memory, thread safety via `ConcurrentSkipListMap`, and history retrieval.

* **`service.ai.SpringAiChatEngine`**: Core RAG logic configuring the `ChatClient` with advisors, memory, and system prompts.

* **`util.DocumentUtils`**: Static helper class configuring Tika, Token Splitting, and Metadata Enrichment.

## Angular Frontend Integration

The backend is explicitly designed to interface with an Angular frontend running on port 4200.

### Frontend Architecture & Services

* **CORS Configuration:** `WebConfig` enables global cross-origin requests from `http://localhost:4200`, meaning Angular's `HttpClient` can communicate seamlessly without preflight rejections.

* **Real-time Streaming (SSE):** The `POST /api/v1/chat` endpoint produces `TEXT_EVENT_STREAM_VALUE`. In Angular, you cannot use a standard `HttpClient.post()` for this. The Angular service must utilize the native browser `EventSource` API (or a library like `@microsoft/fetch-event-source`) to catch the reactive `Flux<String>` chunks as they are emitted by the Spring AI engine.

* **File Uploads:** Angular's `FormData` API should be used to append the file to a `multipart/form-data` request targeting `/api/v1/knowledge-base/upload`.

* **State Management:** The frontend should utilize RxJS `BehaviorSubject` to maintain the active `conversationId` provided by `/api/v1/chat/new` and prepend it to subsequent chat requests.

## API Design & Endpoints

### Chat API (`/api/v1/chat`)

| **Method** | **Endpoint**       | **Description**                                                                             |
| ---------- | ------------------ | ------------------------------------------------------------------------------------------- |
| `POST`     | `/new`             | Initializes a new dialogue memory context and returns a `conversationId`.  <br>             |
| `POST`     | `/` (query vars)   | Streams AI answer based on `conversationId` and `userQuery` using Server-Sent Events.  <br> |
| `GET`      | `/history/{id}`    | Fetches message logs for a specific workspace thread.  <br>                                 |
| `GET`      | `/sessions`        | Fetches dashboard session tracking identifiers and generated titles.  <br>                  |
| `DELETE`   | `?conversationId=` | Executes absolute memory purge for a target conversation.  <br>                             |

### Knowledge Base API (`/api/v1/knowledge-base`)

| **Method** | **Endpoint**    | **Description**                                                             |
| ---------- | --------------- | --------------------------------------------------------------------------- |
| `POST`     | `/upload`       | Ingests a `multipart/form-data` PDF asset, splits, and vectorizes it.  <br> |
| `GET`      | `/files`        | Queries historical data file index listings.  <br>                          |
| `DELETE`   | `/purge?docId=` | Destroys vector chunk segments and relational metadata.  <br>               |

## Database Design & Relationships

The application uses PostgreSQL as a unified datastore handling both standard relational data and high-dimensional vectors.

1. **Relational Layer (****`uploaded_files`****):**

    * Tracks `docId` (UUID), `fileName`, and `uploadedAt`.

2. **Vector Layer (****`vector_store`** **- pgvector managed):**

    * Stores the 768-dimensional embeddings generated by `embeddinggemma`.

    * Uses a Hierarchical Navigable Small World (`HNSW`) index type optimizing for `COSINE_DISTANCE` calculations.

## Engineering Decisions & Patterns

* **Asynchronous Processing:** Generating conversational titles using an LLM is a slow, blocking process. `AiChatEngine` solves this by offloading the task using `Mono.fromCallable()` and subscribing on `Schedulers.boundedElastic()`. This prevents Tomcat's main request threads from starving.

* **Thread Safety:** The application uses a `ConcurrentSkipListMap` to safely cache and sequence conversation titles across multiple simultaneous user requests, avoiding `ConcurrentModificationException` risks.

* **Decoupled Vector & Data Deletion:** When a document is purged, `KnowledgeBaseService` programmatically ensures vectors are wiped via a `Filter.Expression` on the `docId` *before* the JPA repository drops the metadata, preventing orphaned vectors.

## Environment Variables & Configuration

The application is heavily driven by `application.yml` and requires specific environment injections:

| **Variable / YAML Path**                    | **Purpose**                                                                                           |
| ------------------------------------------- | ----------------------------------------------------------------------------------------------------- |
| `GROQ_API_KEY`                              | Must be provided in the environment to authenticate with `api.groq.com`.  <br>                        |
| `spring.ai.openai.embedding.base-url`       | Set to `http://localhost:12434/engines/llama.cpp/v1` for local Dockerized embedding generation.  <br> |
| `spring.ai.vectorstore.pgvector.dimensions` | Strictly enforced to `768` to match the output size of the chosen Gemma model.  <br>                  |
| `TZ` & `PGTZ` (Docker)                      | Enforces the PostgreSQL container to run in absolute `UTC` to standardize timestamp operations.  <br> |

## Running and Deploying

### 1. Start the Database Infrastructure

Ensure Docker is installed, then launch the PostgreSQL pgvector instance:

Bash

```id="r5z0e4"
docker-compose up -d

```

This starts `pgvector:pg16` on port 5432 and mounts a local volume (`pgdata`) for persistence.

### 2. Configure Local Embedding Engine

You must have a local instance of `llama.cpp` serving the `embeddinggemma:300M-Q8_0` model running on port `12434` as expected by the application properties.

### 3. Run the Application

Set your Groq API key and start the Spring Boot application:

Bash

```id="n2l1s7"
export GROQ_API_KEY="your-groq-key"
./mvnw spring-boot:run

```

The server will initialize on port 8080.
