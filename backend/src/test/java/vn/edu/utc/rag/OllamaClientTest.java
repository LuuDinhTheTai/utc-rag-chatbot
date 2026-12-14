package vn.edu.utc.rag;

import static org.assertj.core.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.*;
import vn.edu.utc.rag.config.properties.GroqProperties;
import vn.edu.utc.rag.config.properties.OllamaProperties;
import vn.edu.utc.rag.exception.ApiException;
import vn.edu.utc.rag.integration.ollama.OllamaClient;

class OllamaClientTest {
  HttpServer server;

  OllamaClient client(String response, int status, Duration timeout) throws Exception {
    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext(
        "/",
        exchange -> {
          try {
            byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
          } finally {
            exchange.close();
          }
        });
    server.start();
    return new OllamaClient(
        new OllamaProperties(
            URI.create("http://127.0.0.1:" + server.getAddress().getPort()),
            "qwen3:0.6b",
            "embeddinggemma:300m-qat-q4_0",
            768,
            Duration.ofSeconds(1),
            timeout));
  }

  @AfterEach
  void stop() {
    if (server != null) server.stop(0);
  }

  @Test
  void accepts768Dimensions() throws Exception {
    var ai = client("{\"embeddings\":[[1," + "0,".repeat(766) + "0]]}", 200, Duration.ofSeconds(1));
    assertThat(ai.embed("Question").split(",")).hasSize(768);
  }

  @Test
  void rejectsDimensionMismatch() throws Exception {
    var ai = client("{\"embeddings\":[[1,2]]}", 200, Duration.ofSeconds(1));
    assertThatThrownBy(() -> ai.embed("Question"))
        .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.status).isEqualTo(503));
  }

  @Test
  void upstreamErrorsDoNotLeakResponse() throws Exception {
    var ai = client("{\"error\":\"private upstream trace\"}", 500, Duration.ofSeconds(1));
    assertThatThrownBy(() -> ai.answer("Q", "context"))
        .isInstanceOfSatisfying(
            ApiException.class,
            e -> {
              assertThat(e.status).isEqualTo(503);
              assertThat(e.getMessage()).doesNotContain("private");
            });
  }

  @Test
  void answerParsesTheOllamaResponse() throws Exception {
    var ai = client("{\"message\":{\"content\":\"Câu trả lời\"}}", 200, Duration.ofSeconds(1));
    assertThat(ai.answer("Q", "context")).isEqualTo("Câu trả lời");
  }

  @Test
  void answerIncludesConversationHistoryInChatMessages() throws Exception {
    AtomicReference<String> capturedBody = new AtomicReference<>();
    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext(
        "/",
        exchange -> {
          try {
            capturedBody.set(
                new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] bytes =
                "{\"message\":{\"content\":\"Học phí ngành 7480201 là 17-19 triệu/năm.\"}}"
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
          } finally {
            exchange.close();
          }
        });
    server.start();
    var ai =
        new OllamaClient(
            new OllamaProperties(
                URI.create("http://127.0.0.1:" + server.getAddress().getPort()),
                "qwen3.5:4b",
                "embeddinggemma:300m-qat-q4_0",
                768,
                Duration.ofSeconds(1),
                Duration.ofSeconds(1)));

    String reply =
        ai.answer(
            "Còn học phí thì sao?",
            "[Nguồn 1]\nTrích đoạn:\nHọc phí 17-19 triệu/năm.",
            List.of(
                Map.of("role", "user", "content", "Ngành 7480201 lấy bao nhiêu chỉ tiêu?"),
                Map.of("role", "assistant", "content", "Chỉ tiêu là 180.")));

    assertThat(reply).contains("17-19");
    assertThat(capturedBody.get())
        .contains("Ngành 7480201 lấy bao nhiêu chỉ tiêu?")
        .contains("Chỉ tiêu là 180.")
        .contains("Còn học phí thì sao?");
  }

  @Test
  void groqProviderHandlesAnswerWhileKeepingOllamaForEmbeddings() throws Exception {
    AtomicReference<String> groqAuth = new AtomicReference<>();
    AtomicReference<String> groqPath = new AtomicReference<>();
    AtomicReference<String> groqBody = new AtomicReference<>();
    AtomicReference<String> ollamaPath = new AtomicReference<>();

    HttpServer groqServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    groqServer.createContext(
        "/",
        exchange -> {
          try {
            groqAuth.set(exchange.getRequestHeaders().getFirst("Authorization"));
            groqPath.set(exchange.getRequestURI().getPath());
            groqBody.set(
                new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] bytes =
                "{\"choices\":[{\"message\":{\"content\":\"Ngành 7480201 có chỉ tiêu 180.\"}}]}"
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
          } finally {
            exchange.close();
          }
        });
    groqServer.start();

    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext(
        "/",
        exchange -> {
          try {
            ollamaPath.set(exchange.getRequestURI().getPath());
            byte[] bytes =
                ("{\"embeddings\":[[1," + "0,".repeat(766) + "0]]}")
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
          } finally {
            exchange.close();
          }
        });
    server.start();

    try {
      var ai =
          new OllamaClient(
              new OllamaProperties(
                  URI.create("http://127.0.0.1:" + server.getAddress().getPort()),
                  "qwen3.5:4b",
                  "embeddinggemma:300m-qat-q4_0",
                  768,
                  Duration.ofSeconds(1),
                  Duration.ofSeconds(1)),
              new GroqProperties(
                  "groq",
                  URI.create("http://127.0.0.1:" + groqServer.getAddress().getPort() + "/openai/v1"),
                  "test-groq-key",
                  "qwen/qwen3.8-27b"));

      assertThat(ai.embed("7480201").split(",")).hasSize(768);
      assertThat(ollamaPath.get()).isEqualTo("/api/embed");

      String reply =
          ai.answer(
              "Chỉ tiêu ngành 7480201?",
              "[Nguồn 1]\nTrích đoạn:\nNgành 7480201 chỉ tiêu 180.",
              List.of(Map.of("role", "user", "content", "Hỏi tuyển sinh UTC")));
      assertThat(reply).isEqualTo("Ngành 7480201 có chỉ tiêu 180.");
      assertThat(groqAuth.get()).isEqualTo("Bearer test-groq-key");
      assertThat(groqPath.get()).isEqualTo("/openai/v1/chat/completions");
      assertThat(groqBody.get())
          .contains("qwen/qwen3.8-27b")
          .contains("max_completion_tokens")
          .contains("Hỏi tuyển sinh UTC")
          .contains("Chỉ tiêu ngành 7480201?");
    } finally {
      groqServer.stop(0);
    }
  }

  @Test
  void groqUpstreamErrorDoesNotLeakApiKeyOrTrace() throws Exception {
    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext(
        "/",
        exchange -> {
          try {
            byte[] bytes =
                "{\"error\":{\"message\":\"secret-groq-key rate limit exceeded\"}}"
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(429, bytes.length);
            exchange.getResponseBody().write(bytes);
          } finally {
            exchange.close();
          }
        });
    server.start();

    var ai =
        new OllamaClient(
            new OllamaProperties(
                URI.create("http://127.0.0.1:1"),
                "qwen3.5:4b",
                "embeddinggemma:300m-qat-q4_0",
                768,
                Duration.ofSeconds(1),
                Duration.ofSeconds(1)),
            new GroqProperties(
                "groq",
                URI.create("http://127.0.0.1:" + server.getAddress().getPort()),
                "secret-groq-key",
                "llama-3.3-70b-versatile"));

    assertThatThrownBy(() -> ai.answer("Q", "context"))
        .isInstanceOfSatisfying(
            ApiException.class,
            e -> {
              assertThat(e.status).isEqualTo(503);
              assertThat(e.getMessage()).doesNotContain("secret-groq-key");
            });
  }

  @Test
  void groqPropertiesValidationGuardsEnabledMode() {
    assertThat(new GroqProperties("ollama", null, "", "").isValidConfiguration()).isTrue();
    assertThat(new GroqProperties("", null, "", "").isValidConfiguration()).isTrue();
    assertThat(new GroqProperties("groq", null, "", "qwen/qwen3.8-27b").isValidConfiguration())
        .isFalse();
    assertThat(
            new GroqProperties("groq", null, "test-api-key", "qwen/qwen3.8-27b")
                .isValidConfiguration())
        .isTrue();
    assertThat(new GroqProperties("unknown", null, "test-api-key", "").isValidConfiguration())
        .isFalse();
  }
}
