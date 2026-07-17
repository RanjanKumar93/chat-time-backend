# ChaTime HR Portal 🚀

A high-performance RAG (Retrieval-Augmented Generation) pipeline using Spring Boot AI on the backend, an Angular Signals streaming engine on the frontend, and a local Docker-managed vector space.

---

## 🛠️ Prerequisites & Setup

Follow these exact steps to get the complete application running smoothly on your local machine.

### Step 1: Start the Database Matrix
The data layer uses PostgreSQL with the `pgvector` extension. Spin up the containerized database by running the following command from the root directory:

```bash
docker compose up -d
```

### Step 2: Pull the Semantic Embedding Model
This project runs Docker Desktop Models to compute 768-dimension semantic matrices locally. Ensure your Docker Desktop app is running, and execute this command in your terminal to cache the required embedding weights:

```bash
docker model pull embeddinggemma:300M-Q8_0
```

(Note: If the model is already present on your machine, Docker will instantly skip the download and mark it ready).

### Step 3: Configure Environment Credentials
The core dialogue channel routes directly to Groq cloud infrastructure. You must set your API credential key in your active terminal session before booting up the application server:

* **Windows (CMD):**
```dos
set GROQ_API_KEY=gsk_your_actual_key_here
```

* **Mac / Linux / Git Bash:**
```bash
export GROQ_API_KEY="gsk_your_actual_key_here"
```

---

## 🏃‍♂️ Launching the Platform

### Spring Boot Backend

1. Open the project inside your Java IDE (e.g., IntelliJ IDEA).
2. Allow Maven dependencies to synchronize cleanly.
3. Run the primary entrypoint: `com.ranjan.eatime.EatimeApplication`.
4. The server will bind to port `8080`.

**JVM Set UTC Time**

```-Duser.timezone=UTC```