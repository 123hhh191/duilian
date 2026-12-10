package com.coupletstudio.model;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.http.HttpClient;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import java.util.function.Supplier;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestClientException;

/** DeepSeek 官方 Chat Completions 适配器，统一处理 JSON 输出和可重试的上游故障。 */
@Component
public class DeepSeekClient {
    private static final Logger LOG = LoggerFactory.getLogger(DeepSeekClient.class);
    public static final String PROVIDER = "DEEPSEEK";
    public static final String MODEL = "deepseek-flash";
    public static final String ENDPOINT = "https://api.deepseek.com/chat/completions";
    public static final String CREDENTIAL_REF = "db:deepseek_credential";

    private final RestClient client;
    private final Supplier<String> credential;
    private final ObjectMapper json;

    @Autowired
    public DeepSeekClient(DeepSeekCredential credential, ObjectMapper json) {
        this(credential::resolve, json);
    }

    public DeepSeekClient(String apiKey, ObjectMapper json) {
        this(() -> apiKey == null ? "" : apiKey.strip(), json);
    }

    private DeepSeekClient(Supplier<String> credential, ObjectMapper json) {
        this.credential = credential;
        this.json = json;
        var http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(10));
        // Windows 下默认使用系统信任根，显式指定 Java 信任库时沿用该配置。
        if (System.getProperty("os.name", "").startsWith("Windows")
                && System.getProperty("javax.net.ssl.trustStore") == null) http.sslContext(windowsTrustContext());
        var requests = new JdkClientHttpRequestFactory(http.build());
        requests.setReadTimeout(Duration.ofSeconds(45));
        this.client = RestClient.builder().requestFactory(requests).build();
    }

    public boolean configured() { return !credential.get().isBlank(); }

    public JsonNode complete(String instructions, String input, int maxTokens) {
        String apiKey = credential.get();
        if (apiKey.isBlank()) throw new ModelFailure(false, "服务端未配置 DeepSeek 凭据。");
        try {
            JsonNode response = client.post().uri(ENDPOINT).headers(headers -> headers.setBearerAuth(apiKey))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("model", MODEL, "stream", false, "temperature", 0.5, "thinking", Map.of("type", "disabled"),
                            "response_format", Map.of("type", "json_object"), "max_tokens", maxTokens,
                            "messages", List.of(Map.of("role", "system", "content", instructions),
                                    Map.of("role", "user", "content", input))))
                    .retrieve().body(JsonNode.class);
            if (response == null) throw new ModelFailure(true, "DeepSeek 未返回内容。");
            // 只解析正常结束的最终 JSON 正文，截断或空输出交由任务层处理。
            JsonNode choice = response.path("choices").path(0);
            String content = choice.path("message").path("content").asText("").strip();
            if (content.isEmpty() || !"stop".equals(choice.path("finish_reason").asText())) {
                throw new ModelFailure(false, "DeepSeek 未返回完整的创作结果。");
            }
            JsonNode value = json.readTree(content);
            if (value == null || !value.isObject()) throw new ModelFailure(false, "DeepSeek 返回格式错误。");
            return value;
        } catch (RestClientResponseException error) {
            int status = error.getStatusCode().value();
            throw new ModelFailure(status == 429 || status >= 500, "DeepSeek 返回 HTTP " + status + "。");
        } catch (RestClientException error) {
            Throwable cause = error.getMostSpecificCause();
            LOG.warn("DeepSeek request failed: {} caused by {}", error.getClass().getSimpleName(), cause.getClass().getSimpleName());
            throw new ModelFailure(true, "DeepSeek 连接超时或暂时不可用。");
        } catch (IOException error) {
            throw new ModelFailure(false, "DeepSeek 返回的 JSON 无法解析。");
        }
    }

    private static SSLContext windowsTrustContext() {
        try {
            KeyStore trusted = KeyStore.getInstance("Windows-ROOT");
            trusted.load(null, null);
            var trustManager = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            trustManager.init(trusted);
            SSLContext context = SSLContext.getInstance("TLS");
            context.init(null, trustManager.getTrustManagers(), null);
            return context;
        } catch (GeneralSecurityException | IOException error) {
            throw new IllegalStateException("Cannot initialize Windows certificate trust for DeepSeek", error);
        }
    }

    public static final class ModelFailure extends RuntimeException {
        private final boolean retryable;

        public ModelFailure(boolean retryable, String message) {
            super(message);
            this.retryable = retryable;
        }

        public boolean retryable() { return retryable; }
    }
}
