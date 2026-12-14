# Luồng Hoạt động RAG — UTC RAG Chatbot

Tài liệu này mô tả chi tiết luồng **Retrieval-Augmented Generation (RAG)** hoàn chỉnh của hệ thống chatbot tư vấn tuyển sinh Trường Đại học Giao thông vận tải (UTC), bám sát mã nguồn thực tế trên cả 4 phân hệ: `database` (PostgreSQL 17 + pgvector), `tools` (Python crawler & upload indexer), `backend` (Java 21 / Spring Boot 3.5), `ai` (Ollama local) và `frontend` (React + TypeScript).

---

## 1. Tổng quan Kiến trúc Luồng RAG

Hệ thống RAG tách thành hai đường ống độc lập giao tiếp qua PostgreSQL + `pgvector` và Ollama:

1. **Đường ống Nạp & Lập chỉ mục Tri thức (Offline / Background Ingestion):** thu thập văn bản chính thức từ website UTC hoặc PDF do cán bộ tải lên, bóc tách có cấu trúc, chia đoạn kèm nhãn vị trí (`locator`), sinh vector 768 chiều bằng `embeddinggemma:300m-qat-q4_0` và lưu vào `document_chunks`.
2. **Đường ống Truy xuất Lai & Sinh Câu trả lời (Online Chat RAG):** phân tích câu hỏi và ngữ cảnh nhiều lượt, nhúng truy vấn, chạy Hybrid Search (Vector HNSW + Full-Text tiếng Việt không dấu + khớp mã chính xác theo công thức RRF), kiểm soát ngưỡng bằng chứng chống bịa đặt, gọi `qwen3.5:4b` sinh câu trả lời và lưu nguyên tử kèm trích dẫn.

```mermaid
flowchart TD
    subgraph Ingestion["1. Nạp & Lập chỉ mục Tri thức (tools - Python)"]
        Staff["Cán bộ EDITOR tải PDF (Documents.tsx)"] -->|"POST /api/v1/editorial/document-revisions"| BackendUpload["Backend DocumentService"]
        BackendUpload -->|"Lưu tệp PDF"| VolUploads["Volume: document_uploads (/app/uploads)"]
        BackendUpload -->|"Tạo revision status=INDEXING"| DB[(PostgreSQL 17 + pgvector)]

        Scheduler["crawler-scheduler (định kỳ)"] -->|"Tạo PENDING crawl_jobs"| DB
        Worker["crawler-worker (main.py)"] -->|"1. Ưu tiên claim PDF upload (:ro)"| VolUploads
        Worker -->|"2. Claim crawl_jobs & Streaming BFS"| UTCWeb["Website UTC / UTC2"]

        Worker -->|"HTML / PDF / DOCX Extractor"| Chunker["Structure-Aware Chunker (giữ bảng + sinh locator)"]
        Chunker -->|"Batch /api/embed (768-dim)"| Ollama["ai: Ollama (embeddinggemma + qwen3.5:4b)"]
        Worker -->|"Lưu document_chunks + chuyển PENDING / PUBLISHED"| DB
        Reviewer["Editor hoặc Admin duyệt xuất bản"] -->|"PUT /editorial/documents/{id}/publication"| DB
    end

    subgraph OnlineRAG["2. Phân luồng Hội thoại, Truy xuất Lai & Trả lời Nhiều lượt (backend - Spring Boot)"]
        User["Thí sinh / Sinh viên (Chat.tsx)"] -->|"POST /api/v1/conversations/{id}/messages"| ChatSvc["ChatService (phi giao dịch khi gọi AI)"]
        ChatSvc -->|"Phân loại xã giao / chức năng bot"| Router["ConversationIntentClassifier"]
        Router -->|"GREETING / THANKS / GOODBYE / BOT_*"| Canned["ConversationResponseProvider (không gọi AI/RAG)"]
        Canned -->|"saveConversationalReply (ANSWERED, citations=[])"| Persist["ChatPersistenceService"]
        Router -->|"KNOWLEDGE_QUERY"| DBRead["Đọc tối đa 20 tin nhắn gần nhất"]
        DBRead --> DB
        DBRead -->|"Lọc lượt xã giao, trích mã ngành/cơ sở/năm & nối tiếp"| Analyzer["RagQueryAnalyzer"]
        Analyzer -->|"POST /api/embed"| Ollama
        ChatSvc -->|"Hybrid RRF (HNSW + unaccent FTS + exact code)"| Repo["ChatQueryRepository"]
        Repo <-->|"Top <= 5 chunks (PUBLISHED & source_verified)"| DB
        ChatSvc -->|"POST /api/chat (prompt bám nguồn + <= 6 msg chuyên môn)"| Ollama
        ChatSvc -->|"Khóa hội thoại, kiểm tra lại nguồn & lưu citations"| Persist
        Persist --> DB
    end
```

### Quy ước Model & Ràng buộc Bắt buộc

| Thành phần | Giá trị mặc định | Ghi chú |
| --- | --- | --- |
| Embedding model | `embeddinggemma:300m-qat-q4_0` | Cố định **768 chiều** (`document_chunks.embedding vector(768)`), `truncate: false` |
| SLM sinh câu trả lời | `qwen3.5:4b` | Chạy local CPU trên container `ai`, `think: false`, `temperature: 0.1`, `num_predict: 768` |
| Nguồn dữ liệu hợp lệ | `utc.edu.vn`, `utc2.edu.vn` (HTTPS) | Chỉ phiên bản `status = 'PUBLISHED'`, `source_verified = true`, `revoked_at IS NULL` mới được đưa vào RAG |
| Đặc quyền worker | Role `utc_worker` | Quyền tối thiểu theo `008-worker-permissions-fix.sql`; volume PDF mount chỉ đọc (`:ro`) |

---

## 2. Luồng 1 — Nạp, Bóc tách & Lập chỉ mục Tri thức

Toàn bộ `document_chunks` phục vụ RAG đến từ hai nguồn thực tế: **PDF cán bộ tải lên** và **Live Crawler website UTC**.

### 2.1. Nhánh A — Tài liệu PDF do cán bộ tải lên

1. **Tải lên (`DocumentService.upload`):**
   - Cán bộ có quyền `DOCUMENT_WRITE` gửi multipart PDF (tối đa 20 MiB) kèm `title`, `official_url` (bắt buộc HTTPS thuộc `utc.edu.vn` hoặc `utc2.edu.vn`), `campus_code`, `year`.
   - `PdfInspector` xác thực tệp PDF hợp lệ (từ chối tệp hỏng, mã hóa hoặc 0 trang), tính SHA-256, lưu vào `/app/uploads/<uuid>.pdf` và tạo bản ghi `document_revisions` với `status = 'INDEXING'`, `crawl_job_id = NULL`, `storage_key = <uuid>.pdf`. Trả HTTP `202 Accepted`.
2. **Lập chỉ mục nền (`tools/src/upload_indexer.py` — `UploadRevisionIndexer`):**
   - Trong mỗi vòng lặp của `crawler-worker` (`tools/src/main.py`), worker **ưu tiên** kiểm tra hàng đợi PDF tải lên trước `crawl_jobs`.
   - Claim nguyên tử 1 bản ghi bằng `FOR UPDATE SKIP LOCKED`, cấp `indexing_claim_token`, `indexing_lease_until` và tăng `indexing_attempts`. `LeaseKeeper` gia hạn lease định kỳ trong luồng nền.
   - Đọc tệp từ volume `document_uploads` (`:ro`) có kiểm tra chống path traversal, bóc tách văn bản từng trang kèm nhãn `[Page N]` bằng `PDFExtractor`, chia đoạn bằng `Chunker`, gọi `OllamaEmbedder.embed_batch()` **ngoài transaction DB**.
   - Trong một transaction ngắn có kiểm tra khớp `indexing_claim_token` và lease còn hạn: ghi toàn bộ `document_chunks` (gồm cả `locator`), kiểm chứng số lượng/vị trí liên tục `0..N-1`/không có vector null, rồi chuyển trạng thái **`INDEXING -> PENDING`**.
   - Nếu lỗi tạm thời (mạng/timeout Ollama) và còn lượt thử: lùi `indexing_lease_until` theo backoff để thử lại. Nếu lỗi vĩnh viễn (PDF scan dạng ảnh không có lớp văn bản, tệp hỏng, sai model hoặc hết số lần thử): dọn chunk dở dang và chuyển **`INDEXING -> FAILED`** kèm `indexing_error`.
3. **Kiểm duyệt & Xuất bản (`DocumentService.publish`):**
   - Cán bộ có quyền `DOCUMENT_REVIEW` (`EDITOR` hoặc `ADMIN`) kiểm tra bản `PENDING` trên giao diện **Tài liệu RAG** (`Documents.tsx`) và bấm **Duyệt và xuất bản**.
   - Backend kiểm tra bản ghi có `chunks > 0`, đúng `embedding_model`, URL chính thức hợp lệ và khớp `If-Match` ETag; chuyển bản cũ sang `ARCHIVED` và đánh dấu bản mới `status = 'PUBLISHED'`, `source_verified = true`.

### 2.2. Nhánh B — Thu thập tự động từ Website UTC (Live Crawler)

1. **Lập lịch (`tools/src/scheduler.py` — `CrawlScheduler`):**
   - Định kỳ quét các nguồn `enabled = true` trong `crawl_sources` (mặc định seed sẵn `https://tuyensinh.utc.edu.vn` chu kỳ 6h và `https://tuyensinh.utc2.edu.vn` chu kỳ 12h).
   - Tạo `crawl_jobs` trạng thái `PENDING` (chống trùng bằng partial unique index `WHERE status IN ('PENDING', 'RUNNING')`). Quản trị viên (`ADMIN`) cũng có thể kích hoạt thủ công qua `POST /api/v1/ops/crawl-jobs`.
2. **Thu thập & Bóc tách (`tools/src/crawler.py` — `CrawlEngine`):**
   - Claim job có lease + token fencing (`JobManager` + `LeaseKeeper`), tuân thủ `robots.txt`, `Crawl-delay`, rate limit và bảo vệ SSRF / DNS pinning (`HTTPClient` + `SecurityValidator`).
   - **Sitemap hoặc Streaming BFS:** Nếu `sitemap.xml` có dữ liệu thì phân tích sitemap; nếu không (ví dụ HTTP 404 trên cổng Drupal UTC), chuyển sang **Streaming BFS (`_crawl_from_homepage`)** — mỗi trang HTML/PDF/DOCX tải về được bóc tách, embed và lưu DB ngay trong một lượt fetch (không fetch lặp 2 lần), hỗ trợ chuẩn hóa URL dạng `?q=node/...` (`URLDiscovery`).
   - **Bóc tách sạch có cấu trúc:**
     - `HTMLExtractor`: loại bỏ menu, header, footer, sidebar, breadcrumb, form; ưu tiên vùng nội dung chính (`main`, `article`, `.region-content`, `#content`); giữ nguyên cấp tiêu đề (`# .. ######`) và bảng HTML (`cột 1 | cột 2 | cột 3`).
     - `PDFExtractor`: giữ nhãn `[Page N]`, từ chối trích xuất dở dang (`partial_extraction`).
     - `DOCXExtractor`: chống ZIP bomb, từ chối `.doc` cũ, giữ đúng thứ tự đoạn văn, tiêu đề và bảng.
3. **Chia đoạn bảo toàn ngữ cảnh & Sinh `locator` (`tools/src/chunker.py`):**
   - Kích thước mặc định: `min=100`, `target=512`, `max=1024` ký tự, `overlap=80` ký tự (an toàn trong cửa sổ ngữ cảnh của `embeddinggemma`).
   - Giữ trọn bảng nhỏ trong 1 chunk; nếu bảng vượt `max_chunk_size`, cắt theo từng dòng nhưng **tự động lặp lại dòng tiêu đề cột** lên đầu mỗi chunk tiếp theo.
   - Theo dõi độc lập nhãn trang `[Page N]` (`Trang N`) và tiêu đề mục `# ...` để sinh trường `locator` (ví dụ: `Trang 3 · Chỉ tiêu tuyển sinh 2026` hoặc `Mục: Phương thức xét tuyển`).
4. **Khử trùng lặp & Xuất bản (`tools/src/revision_processor.py`):**
   - Tính `content_hash` trên văn bản trích xuất; nếu `(document_id, content_hash, pipeline_key, embedding_model)` đã tồn tại ở trạng thái `PENDING`/`PUBLISHED`/`ARCHIVED`/`REVOKED` thì bỏ qua không embed lại.
   - Khi `CRAWLER_AUTO_PUBLISH=true`, tự động lưu trữ bản cũ (`ARCHIVED`) và xuất bản bản mới (`PUBLISHED`, `source_verified = true`) kèm `locator` vào `document_chunks`.

### 2.3. Sơ đồ Trạng thái Phiên bản Tài liệu (`document_revisions`)

```mermaid
stateDiagram-v2
    [*] --> INDEXING : Tải PDF hoặc Crawler bắt đầu xử lý
    INDEXING --> PENDING : Lập chỉ mục xong (PDF upload / auto_publish=false)
    INDEXING --> PUBLISHED : Lập chỉ mục xong (Crawler auto_publish=true)
    INDEXING --> FAILED : Lỗi vĩnh viễn (PDF scan rỗng, hỏng, vượt max attempts)
    PENDING --> PUBLISHED : EDITOR / ADMIN duyệt & xuất bản
    PUBLISHED --> ARCHIVED : Có phiên bản mới thay thế hoặc URL bị xóa (404/410)
    PUBLISHED --> REVOKED : EDITOR / ADMIN thu hồi nguồn (tự loại khỏi RAG ngay lập tức)
    ARCHIVED --> PUBLISHED : EDITOR / ADMIN khôi phục bản có chunks hợp lệ
```

> **Lưu ý về bản ghi tham chiếu seed:** Hai bản ghi `pipeline_key = 'utc-module-seed-2026'` và `'utc-score-conversion-2026'` được khởi tạo ở trạng thái `ARCHIVED`, `embedding_model = 'NONE'`, `0 chunks` chỉ để làm khóa ngoại cho các module dữ liệu (quy đổi điểm, học phí, hướng dẫn), không thuộc kho chỉ mục RAG và không thể xuất bản thành tài liệu RAG.

---

## 3. Luồng 2 — Truy xuất Lai (Hybrid RRF) & Sinh Câu trả lời Nhiều lượt

Luồng xử lý một lượt hỏi đáp tại `POST /api/v1/conversations/{id}/messages` (`ChatController` → `ChatService` → `RagQueryAnalyzer` / `ChatQueryRepository` / `OllamaClient` → `ChatPersistenceService`) tuân thủ nghiêm ngặt quy tắc **không giữ transaction DB khi gọi AI**.

```mermaid
sequenceDiagram
    participant UI as Frontend (Chat.tsx)
    participant Svc as ChatService (No Tx)
    participant Rtr as ConversationIntentClassifier
    participant An as RagQueryAnalyzer
    participant Repo as ChatQueryRepository (Short Read Tx)
    participant AI as OllamaClient (ai:11434)
    participant Store as ChatPersistenceService (Short Write Tx)

    UI->>Svc: POST /conversations/{id}/messages (client_message_id, content)
    Svc->>Store: ownership, validation, replay(), rate limit
    alt Trùng client_message_id
        Store-->>UI: 200 OK (trả lại cặp tin nhắn đã lưu) hoặc 409 Conflict (nếu đổi nội dung)
    end
    Svc->>Rtr: classify(question)
    alt Lượt xã giao / hỏi chức năng bot (GREETING, THANKS, GOODBYE, BOT_IDENTITY, BOT_CAPABILITIES)
        Svc->>Store: saveConversationalReply(..., status=ANSWERED, citations=[])
        Store-->>UI: 201 Created (không gọi Ollama hay Hybrid Search)
    else KNOWLEDGE_QUERY (bao gồm câu xã giao kèm câu hỏi tuyển sinh)
        Svc->>Repo: countPublishedVerifiedRevisions() & findRecentMessagesForSend(id, 20)
        Svc->>An: analyze(question, recentMessages) [lọc bỏ lượt xã giao thuần túy]
        An-->>Svc: RetrievalPlan(embeddingQuery, lexicalQuery, code1, code2, campusHint, yearHint)
        Svc->>AI: POST /api/embed (embeddingQuery) [Không giữ DB connection]
        AI-->>Svc: vector(768)
        Svc->>Repo: findHybridDocumentChunksForSend(vector, lex, code1, code2, campus, year)
        Repo-->>Svc: Top <= 5 chunks đa dạng nguồn
        alt chunks rỗng (không vượt ngưỡng bằng chứng)
            Svc->>Store: save(..., status=INSUFFICIENT_EVIDENCE)
        else có chunks đạt chuẩn
            Svc->>AI: POST /api/chat (system prompt + history <= 6 msgs chuyên môn + [Nguồn #] + question)
            AI-->>Svc: Câu trả lời tiếng Việt bám nguồn
            Svc->>Store: Lock hội thoại (FOR UPDATE), xác minh lại revisions PUBLISHED & lưu USER/ASSISTANT + citations
        end
        Store-->>UI: 201 Created (user_message + assistant_message + citations có locator)
    end
```

### 3.0. Phân luồng Hội thoại Xã giao (`ConversationIntentClassifier` & `ConversationResponseProvider`)

Đặt tại `backend/src/main/java/vn/edu/utc/rag/service/chat/`, thực thi trong `ChatService.send()` ngay sau bước kiểm tra quyền sở hữu hội thoại, validate dữ liệu, kiểm tra replay (`client_message_id`) và rate limit — trước khi kiểm tra `document_revisions` hay gọi Ollama:

- **6 nhóm ý định (`ConversationIntent`):** `GREETING`, `THANKS`, `GOODBYE`, `BOT_IDENTITY`, `BOT_CAPABILITIES`, và mặc định `KNOWLEDGE_QUERY`.
- **Khớp toàn câu nghiêm ngặt (rule-based):** chuẩn hóa bỏ dấu tiếng Việt (`đ -> d`), không phân biệt hoa/thường, bỏ emoji/dấu câu thừa và chỉ nhận diện khi **toàn bộ tin nhắn** là câu xã giao hoặc hỏi thông tin/chức năng bot. Mọi câu pha trộn (ví dụ *"Xin chào, chỉ tiêu ngành 7480201 năm 2026?"* hoặc *"Cảm ơn bạn, thế còn học phí thì sao?"*) và mọi trường hợp mơ hồ đều đi vào `KNOWLEDGE_QUERY`.
- **Không phá vỡ strict-RAG & API contract:** nhánh xã giao không gọi `OllamaClient`, không truy vấn `document_chunks`, lưu qua `ChatPersistenceService.saveConversationalReply()` với `answer_status = 'ANSWERED'` và `citations = []`, vẫn giữ khóa hội thoại `FOR UPDATE`, idempotency replay (HTTP `200`), kiểm tra xung đột `client_message_id` (HTTP `409`) và lịch sử hội thoại đầy đủ để người dùng xem lại.

### 3.1. Phân tích Truy vấn & Hội thoại Nhiều lượt Không tốn LLM phụ (`RagQueryAnalyzer`)

Đặt tại `backend/src/main/java/vn/edu/utc/rag/service/chat/RagQueryAnalyzer.java`, chạy hoàn toàn bằng luật xác định (< 1 ms trên CPU):

- **Trích xuất thực thể đặc thù tuyển sinh UTC:**
  - Mã ngành & biến thể: `7480201`, `7520130 QT`, `7580201 QT1`, `7520116- ĐS`...
  - Mã đăng ký xét tuyển: `GHA01`, `GHA14QT`, `GSA...`
  - Phương thức / kỳ thi: `PT1..PT6`, `HSA`, `TSA`, `ĐGNL`, `ĐGTD`, `IELTS`
  - Tổ hợp môn: `A00`, `A01`, `C01`, `D01`, `D07`, `X06`, `V00`...
  - Năm tuyển sinh (`2020..2035`) và cơ sở (`GHA` cho Hà Nội / cơ sở chính; `GSA` cho Phân hiệu TP.HCM / UTC2; nếu câu hỏi so sánh cả 2 cơ sở thì giữ trung lập `""`).
- **Mở rộng câu hỏi nối tiếp & Bảo toàn ngữ cảnh qua lượt xã giao (Contextual Carry-over):**
  - Đọc tối đa **20 tin nhắn gần nhất** (có giới hạn cứng, không đọc vô hạn), dùng chung `ConversationIntentClassifier` để loại bỏ các cặp lượt xã giao thuần túy (tin nhắn người dùng thuộc nhóm xã giao và câu trả lời kế tiếp của trợ lý) trước khi chọn `anchorTurn` và cắt gọn lại tối đa **6 tin nhắn chuyên môn gần nhất** để gửi cho LLM.
  - Nhờ đó, chuỗi *"Chỉ tiêu ngành 7480201 năm 2026?" → "Cảm ơn bạn!" → "Thế học phí thì sao?"* vẫn kế thừa đúng mã ngành `7480201` và năm `2026`, trong khi toàn bộ lịch sử gốc vẫn được giữ nguyên trong cơ sở dữ liệu cho giao diện người dùng.
  - Nếu câu hỏi hiện tại mang tính nối tiếp/tỉnh lược (*"còn học phí thì sao?"*, *"ngành đó xét tổ hợp nào?"*, *"thế điểm chuẩn?"* hoặc ngắn ≤ 8 từ và không có mã ngành riêng), bộ phân tích tự động kế thừa câu hỏi chủ thể gần nhất vào `embeddingQuery`, `lexicalQuery`, `exactCode`, `campusHint` và `yearHint` (vẫn giữ nguyên văn câu hỏi gốc của người dùng để lưu và hiển thị).
- **Xây dựng truy vấn từ khóa không dấu:** chuẩn hóa Unicode NFD (bỏ dấu tiếng Việt, `đ -> d`), lọc stop-words thông dụng và nối các từ khóa cốt lõi bằng toán tử `OR` để đưa vào `websearch_to_tsquery('simple', public.immutable_unaccent(:lex))`.

### 3.2. Truy xuất Lai Hybrid Search & Reciprocal Rank Fusion (`ChatQueryRepository`)

Triển khai trong `ChatQueryRepository.findHybridDocumentChunksForSend`, chỉ tìm trong tập `r.status = 'PUBLISHED' AND r.source_verified AND r.revoked_at IS NULL`:

1. **Nhánh Ngữ nghĩa (`sem_pool`):** sử dụng chỉ mục `idx_document_chunks_embedding_hnsw` lấy Top 20 đoạn có khoảng cách cosine `(ch.embedding <=> q_vec) < 0.72`.
2. **Nhánh Từ khóa & Mã chính xác (`lex_pool`):** sử dụng chỉ mục GIN `idx_document_chunks_fts_gin` và `idx_document_revisions_title_fts_gin` kết hợp kiểm tra ranh giới từ (`\y...\y`) trên tối đa 2 mã chính xác (`code1`, `code2`), xếp hạng theo `code_hits * 2.0 + ts_rank_cd(title_A || body_B, q_ts)` lấy Top 20.
3. **Hợp nhất điểm RRF + Ưu tiên Metadata:**
   $$\text{score} = \frac{1}{60 + r_{\text{sem}}} + \frac{1.15}{60 + r_{\text{lex}}} + 0.025 \times \text{code\_hits} + \beta_{\text{campus}} + \beta_{\text{year}}$$
   - Khớp đúng cơ sở (`GHA`/`GSA`): `+0.012`; khác cơ sở đang hỏi: `-0.010`.
   - Khớp đúng năm: `+0.012`; khác năm đang hỏi: `-0.008`; không nêu năm thì cộng nhẹ điểm tươi mới cho năm gần hơn.
4. **Cổng kiểm soát bằng chứng (Anti-hallucination Evidence Gate):**
   Một ứng viên chỉ được giữ lại nếu thỏa ít nhất một điều kiện:
   - Khoảng cách vector mạnh: `sem_dist < 0.60`; **hoặc**
   - Khoảng cách vector vùng biên có kiểm chứng từ khóa: `sem_dist < 0.72` và (`lex_rank_raw > 0.05` hoặc `code_hits > 0`); **hoặc**
   - Khớp trực tiếp mã ngành / mã phương thức chính xác (`code_hits > 0`).
   - Nếu không có đoạn nào vượt cổng, hệ thống **không gọi LLM** mà trả thẳng câu từ chối chuẩn với `answer_status = 'INSUFFICIENT_EVIDENCE'`.
5. **Đa dạng hóa & Giới hạn ngân sách ngữ cảnh:**
   Dùng `ROW_NUMBER() OVER (PARTITION BY revision_id ...)` giữ tối đa **2 đoạn mỗi văn bản**, tổng tối đa **5 đoạn**, mỗi đoạn giới hạn 1.800 ký tự để phù hợp năng lực suy luận CPU của `qwen3.5:4b`.

### 3.3. Sinh Câu trả lời Bám nguồn & Lưu Nguyên tử (`OllamaClient` & `ChatPersistenceService`)

- **Cấu trúc ngữ cảnh gửi SLM:** mỗi đoạn được đánh số `[Nguồn 1]..[Nguồn 5]` kèm đầy đủ `Tên tài liệu`, `Vị trí` (`locator`), `URL nguồn`, `Năm tuyển sinh`, `Cơ sở` và `Trích đoạn`.
- **Lịch sử hội thoại:** truyền tối đa 6 tin nhắn gần nhất (mỗi tin nhắn cắt gọn tối đa 600 ký tự) giữa `system` prompt và `user` prompt hiện tại. `system` prompt yêu cầu chỉ dùng lịch sử để hiểu chủ thể đang hỏi tiếp, mọi số liệu phải lấy từ `[Nguồn #]` hiện tại, không suy đoán và không tự bịa URL.
- **Lưu nguyên tử (`ChatPersistenceService.save`):**
  - Mở transaction ngắn **sau khi** Ollama đã trả lời xong.
  - Khóa dòng hội thoại (`FOR UPDATE`), kiểm tra lại replay idempotency, xác minh lại **toàn bộ `revision_id` được trích dẫn vẫn đang `PUBLISHED`, `source_verified = true`, `revoked_at IS NULL`** (chống race condition nếu cán bộ vừa thu hồi nguồn trong lúc LLM đang sinh).
  - Ghi đồng thời tin nhắn `USER`, tin nhắn `ASSISTANT` (`ANSWERED` / `INSUFFICIENT_EVIDENCE`) và bảng `message_citations` (lưu `chunk_id`, `source_title`, `source_url`, `source_year`, `locator`). Nếu Ollama lỗi (503/504), không có tin nhắn dang dở nào bị ghi vào DB.

---

## 4. Luồng 3 — Giao diện Người dùng & Quản trị Tri thức (`frontend`)

- **Khung tư vấn (`frontend/src/Chat.tsx`, `ChatAnswer.tsx`):**
  - Màn hình chào mừng tải danh sách câu hỏi gợi ý từ `GET /api/v1/chat-suggestions`.
  - Hỗ trợ `Enter` để gửi nhanh (`Shift + Enter` xuống dòng), giữ `client_message_id` để bấm **Thử gửi lại** an toàn khi mạng/AI timeout mà không tạo trùng tin nhắn.
  - Hiển thị câu trả lời Markdown (bảng, danh sách, liên kết đã qua kiểm tra `safeUrl`), gom nhóm nguồn trích dẫn theo văn bản kèm các thẻ pill vị trí (`locator`, ví dụ `Trang 4 · Chỉ tiêu tuyển sinh`), và nút đánh giá phản hồi `Hữu ích / Chưa hữu ích`.
- **Quản trị tài liệu RAG (`frontend/src/staff/Documents.tsx`):**
  - Tải lên PDF, tự động polling trạng thái mỗi 5 giây khi `INDEXING`, tự dừng khi chuyển `PENDING` hoặc `FAILED`.
  - Ẩn nút xuất bản đối với bản ghi lỗi (`FAILED`) và bản ghi tham chiếu không có chỉ mục (`embedding_model = 'NONE'`).
  - Hỗ trợ `EDITOR` và `ADMIN` duyệt xuất bản (với khóa lạc quan `ETag` / `If-Match`) và thu hồi nguồn đã xác minh (`REVOKED`).
- **Vận hành đồng bộ (`frontend/src/staff/Operations.tsx`):**
  - Hiển thị danh sách nguồn crawl, chu kỳ tự động, nút kích hoạt đồng bộ thủ công và lịch sử tác vụ kèm trạng thái tiếng Việt, thời điểm hoàn tất và chi tiết cảnh báo/lỗi.

---

## 5. Bảng Dữ liệu & Chỉ mục Phục vụ RAG

| Bảng / Đối tượng | Vai trò trong luồng RAG |
| --- | --- |
| `crawl_sources` | Cấu hình nguồn crawl (`base_url`, `sitemap_url`, `crawl_interval_hours`, `allowed/excluded_path_patterns`, `rate_limit_seconds`) |
| `crawl_jobs` | Hàng đợi tác vụ crawl có lease (`status`, `claim_token`, `lease_until`, `attempt_no`, `completed_at`, `error_message`) |
| `knowledge_documents` | Danh tính tài liệu theo `canonical_url` và `publication_version` (cho ETag xuất bản) |
| `document_revisions` | Phiên bản tài liệu theo `(document_id, content_hash, pipeline_key, embedding_model)`, trạng thái duyệt/thu hồi, cột lease cho PDF upload (`indexing_claim_token`, `indexing_lease_until`, `indexing_attempts`, `indexing_error`) |
| `document_chunks` | Đoạn văn bản đã chia (`position`, `body`, `locator`, `embedding vector(768)`) |
| `idx_document_chunks_embedding_hnsw` | Chỉ mục HNSW (`vector_cosine_ops`) tăng tốc truy vấn vector |
| `idx_document_chunks_fts_gin` | Chỉ mục GIN Full-Text tiếng Việt không dấu trên `body` |
| `idx_document_revisions_title_fts_gin` | Chỉ mục GIN Full-Text tiếng Việt không dấu trên `title` |
| `idx_document_revisions_upload_queue` | Partial index cho hàng đợi PDF upload chờ worker lập chỉ mục |
| `conversations`, `messages`, `message_citations`, `chat_feedback_entries`, `chat_suggestions` | Lưu hội thoại (khách 24h / tài khoản đã đăng nhập), lịch sử nhiều lượt, trích dẫn nguồn có `locator`, đánh giá phản hồi và câu hỏi gợi ý |

---

## 6. Bộ Kịch bản Kiểm thử Chất lượng Chatbot RAG

Sau khi đã có ít nhất một tài liệu ở trạng thái **`PUBLISHED`** (từ PDF đã duyệt xuất bản hoặc bài viết từ crawler), có thể kiểm chứng nhanh chất lượng theo 5 nhóm câu hỏi sau trên giao diện Chat:

1. **Khớp mã ngành & số liệu chính xác (Hybrid Exact-Code):**
   - Ví dụ: *"Chỉ tiêu và tổ hợp xét tuyển của mã ngành 7480201 là gì?"*
   - **Kỳ vọng:** Truy xuất đúng bảng/đoạn chứa `7480201`, trả đúng số liệu và hiển thị pill vị trí `Trang ...` dưới phần **Nguồn tham khảo**.
2. **Hội thoại nhiều lượt tỉnh lược (Multi-turn Carry-over):**
   - Lượt 1: *"Thông tin tuyển sinh ngành Kỹ thuật ô tô (7520130) năm 2025?"*
   - Lượt 2: *"Còn tổ hợp môn và phương thức xét tuyển ngành đó thì sao?"*
   - **Kỳ vọng:** Lượt 2 tự kế thừa chủ thể ngành ở lượt 1, không hỏi ngược vô lý và giữ đúng trích dẫn nguồn.
3. **Phân biệt phạm vi Cơ sở & Năm (Metadata Boosting):**
   - Hỏi riêng về **cơ sở Hà Nội (GHA)** rồi hỏi tiếp về **Phân hiệu TP.HCM (GSA)**; xác nhận câu trả lời đối chiếu rõ cơ sở và năm của tài liệu.
4. **Chống bịa đặt ngoài phạm vi (Evidence Gate):**
   - Hỏi một nội dung không có trong bất kỳ tài liệu UTC đã xuất bản nào (ví dụ: *"Điểm chuẩn năm 2030 của Đại học Y Hà Nội là bao nhiêu?"*).
   - **Kỳ vọng:** Hệ thống không bịa số liệu, trả về trạng thái `INSUFFICIENT_EVIDENCE` kèm thông báo chưa có đủ nguồn UTC đã xác minh.
5. **Hiệu lực thu hồi nguồn tức thì (Revocation Consistency):**
   - Thu hồi (`REVOKED`) một phiên bản tài liệu trên tab **Tài liệu RAG**, sau đó hỏi lại câu hỏi chỉ nằm trong tài liệu đó; xác nhận chatbot lập tức ngừng sử dụng nguồn đã thu hồi.
