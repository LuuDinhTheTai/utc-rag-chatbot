package vn.edu.utc.rag.config.properties;

import jakarta.validation.constraints.AssertTrue;
import java.net.URI;
import java.util.Locale;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("app.groq")
public record GroqProperties(String provider, URI baseUrl, String apiKey, String model) {

  private static final URI DEFAULT_BASE_URL = URI.create("https://api.groq.com/openai/v1");
  private static final String DEFAULT_MODEL = "qwen/qwen3.8-27b";

  public boolean isEnabled() {
    return "groq".equalsIgnoreCase(provider == null ? "" : provider.trim());
  }

  public URI effectiveBaseUrl() {
    return baseUrl == null ? DEFAULT_BASE_URL : baseUrl;
  }

  public String effectiveModel() {
    return model == null || model.isBlank() ? DEFAULT_MODEL : model.trim();
  }

  @AssertTrue(message = "Invalid LLM_PROVIDER or missing GROQ_API_KEY when LLM_PROVIDER=groq.")
  public boolean isValidConfiguration() {
    String normalized =
        provider == null || provider.isBlank()
            ? "ollama"
            : provider.trim().toLowerCase(Locale.ROOT);
    if (!Set.of("ollama", "groq").contains(normalized)) {
      return false;
    }
    if (!"groq".equals(normalized)) {
      return true;
    }
    URI target = effectiveBaseUrl();
    return apiKey != null
        && !apiKey.isBlank()
        && target.getHost() != null
        && Set.of("http", "https").contains(target.getScheme())
        && !effectiveModel().isBlank();
  }
}

