package com.park.om.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * OpenAI 兼容协议的对话服务（不引入任何 AI 框架，JDK HttpClient 直连）。
 *
 * - 非流式：读取 choices[0].message.content
 * - 流式：读取 SSE data: 帧，取 choices[0].delta.content
 * - 模型级联：主模型（带退避重试） -> 备用模型 -> 免费兜底网关
 *
 * 失败语义（与前端 SSE 约定一致）：
 *   AI_OVERLOAD:  上游限流/过载 -> 立即换模型
 *   STREAM_BROKEN: 已经吐字后流中断 -> 绝不重试，避免重复文本
 */
@Service
public class OpenAiChatService {

    @Value("${ai.base-url:https://text.pollinations.ai/openai}")
    private String baseUrl;
    @Value("${ai.api-key:}")
    private String apiKey;
    @Value("${ai.model:openai}")
    private String model;
    @Value("${ai.fallback-models:}")
    private String fallbackModels;
    @Value("${ai.fallback-base-url:}")
    private String fallbackBaseUrl;
    /** 需要关闭思考（thinking:{type:disabled}）的模型，逗号分隔 */
    @Value("${ai.no-thinking-models:}")
    private String noThinkingModels;

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10)).build();
    private final ObjectMapper om = new ObjectMapper();

    /** 流式回调：onDelta 为正文，onReasoning 为思考模型的过程文本 */
    public interface DeltaListener {
        void onDelta(String chunk);
        default void onReasoning(String chunk) {}
    }

    /** 非流式对话（带模型级联） */
    public String chat(List<Map<String, Object>> messages) {
        Exception lastErr = null;
        for (String m : modelChain()) {
            int tries = m.equals(firstModel()) ? 2 : 1;
            for (int attempt = 1; attempt <= tries; attempt++) {
                try {
                    return callOnce(messages, baseUrl, apiKey, m, false, null);
                } catch (Exception e) {
                    lastErr = e;
                    String msg = String.valueOf(e.getMessage());
                    if (msg.startsWith("AI_OVERLOAD")) break;
                    if (attempt < tries) backoff(attempt);
                }
            }
        }
        if (hasText(fallbackBaseUrl) && !fallbackBaseUrl.equals(baseUrl)) {
            try { return callOnce(messages, fallbackBaseUrl, "", "openai", false, null); }
            catch (Exception ignored) { /* 保留主网关错误 */ }
        }
        throw lastErr instanceof RuntimeException re ? re
                : new IllegalStateException("AI 服务不可用", lastErr);
    }

    /** 流式对话（带模型级联） */
    public String chatStream(List<Map<String, Object>> messages, DeltaListener listener) {
        Exception lastErr = null;
        for (String m : modelChain()) {
            int tries = m.equals(firstModel()) ? 2 : 1;
            for (int attempt = 1; attempt <= tries; attempt++) {
                try {
                    return callOnce(messages, baseUrl, apiKey, m, true, listener);
                } catch (Exception e) {
                    lastErr = e;
                    String msg = String.valueOf(e.getMessage());
                    if (msg.startsWith("STREAM_BROKEN")) throw e;
                    if (msg.startsWith("AI_OVERLOAD")) break;
                    if (attempt < tries) backoff(attempt);
                }
            }
        }
        if (hasText(fallbackBaseUrl) && !fallbackBaseUrl.equals(baseUrl)) {
            try { return callOnce(messages, fallbackBaseUrl, "", "openai", true, listener); }
            catch (Exception ignored) { /* 保留主网关错误 */ }
        }
        throw lastErr instanceof RuntimeException re ? re
                : new IllegalStateException("AI 服务不可用", lastErr);
    }

    private String callOnce(List<Map<String, Object>> messages, String url, String key,
                            String modelName, boolean stream, DeltaListener listener) {
        Map<String, Object> body = new HashMap<>();
        body.put("model", modelName);
        body.put("stream", stream);
        body.put("messages", messages);
        applyThinking(body, modelName);
        String json;
        try { json = om.writeValueAsString(body); }
        catch (Exception e) { throw new IllegalStateException("序列化请求失败", e); }

        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url.replaceAll("/+$", "") + "/chat/completions"))
                .timeout(Duration.ofSeconds(stream ? 90 : 60))
                .header("Content-Type", "application/json")
                .header("User-Agent", "park-om-ai/1.0");
        if (stream) builder.header("Accept", "text/event-stream");
        if (hasText(key)) builder.header("Authorization", "Bearer " + key);
        HttpRequest req = builder.POST(HttpRequest.BodyPublishers.ofString(json)).build();

        try {
            if (!stream) {
                HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() / 100 != 2) throw httpError(resp.statusCode(), resp.body());
                JsonNode content = om.readTree(resp.body())
                        .path("choices").path(0).path("message").path("content");
                if (content.isMissingNode() || content.asText().isBlank())
                    throw new IllegalStateException("AI 返回内容为空");
                return content.asText();
            }
            HttpResponse<java.io.InputStream> resp = http.send(req, HttpResponse.BodyHandlers.ofInputStream());
            if (resp.statusCode() / 100 != 2) {
                String err = new String(resp.body().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                throw httpError(resp.statusCode(), err);
            }
            return readStream(resp.body(), listener);
        } catch (java.io.IOException e) {
            throw new IllegalStateException("STREAM_BROKEN: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("AI 调用被中断", e);
        }
    }

    private String readStream(java.io.InputStream in, DeltaListener listener) throws java.io.IOException {
        StringBuilder full = new StringBuilder();
        try (java.io.BufferedReader r = new java.io.BufferedReader(
                new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (!line.startsWith("data:")) continue;
                String payload = line.substring(5).trim();
                if (payload.isEmpty() || "[DONE]".equals(payload)) continue;
                try {
                    JsonNode delta = om.readTree(payload).path("choices").path(0).path("delta");
                    String reasoning = delta.path("reasoning_content").asText("");
                    if (!reasoning.isEmpty() && listener != null) listener.onReasoning(reasoning);
                    String chunk = delta.path("content").asText("");
                    if (!chunk.isEmpty()) {
                        full.append(chunk);
                        if (listener != null) listener.onDelta(chunk);
                    }
                } catch (Exception ignore) { /* 单帧解析失败不影响整体 */ }
            }
        }
        if (full.length() == 0) throw new IllegalStateException("AI 流式返回内容为空");
        return full.toString();
    }

    private IllegalStateException httpError(int status, String body) {
        String b = truncate(body);
        if (status == 429 && (b.contains("1302") || b.contains("1305")))
            return new IllegalStateException("AI_OVERLOAD: " + b);
        if (status == 429 || status == 408 || status / 100 == 5)
            return new IllegalStateException("AI 服务繁忙 (" + status + ")");
        return new IllegalStateException("AI 服务返回 " + status + "：" + b);
    }

    private void applyThinking(Map<String, Object> body, String modelName) {
        if (!hasText(noThinkingModels)) return;
        for (String n : noThinkingModels.split(",")) {
            if (n.trim().equals(modelName)) { body.put("thinking", Map.of("type", "disabled")); return; }
        }
    }

    private List<String> modelChain() {
        List<String> out = new ArrayList<>();
        if (hasText(model)) out.add(model.trim());
        if (hasText(fallbackModels))
            for (String m : fallbackModels.split(","))
                if (!m.trim().isEmpty() && !out.contains(m.trim())) out.add(m.trim());
        return out;
    }

    private String firstModel() { return hasText(model) ? model.trim() : ""; }

    private void backoff(int attempt) {
        try { Thread.sleep(1500L * attempt); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    private static boolean hasText(String s) { return s != null && !s.isBlank(); }

    private static String truncate(String s) { return s == null ? "" : (s.length() > 300 ? s.substring(0, 300) : s); }
}
