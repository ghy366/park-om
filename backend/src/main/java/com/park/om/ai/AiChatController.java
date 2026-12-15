package com.park.om.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.park.om.common.Result;
import com.park.om.security.LoginUser;
import com.park.om.security.SecurityUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 园区 AI 助手接口。
 *
 * - 登录后可用（@PreAuthorize dashboard:view，四类角色均有）
 * - 非流式 /ai/chat 与流式 /ai/chat/stream 共用同一套系统提示词
 * - 流式协议固定五事件：meta / reasoning / delta / done / error
 * - 免费网关不支持 SSE 时（ai.stream-enabled=false），仍按同一协议一次性下发全文
 */
@Tag(name = "AI 助手")
@RestController
@RequestMapping("/ai")
@RequiredArgsConstructor
public class AiChatController {

    private static final int MAX_MESSAGE = 2000;
    private static final int MAX_HISTORY = 16;

    private final OpenAiChatService ai;
    private final AiContextService contextService;
    private final ObjectMapper om = new ObjectMapper();

    @Value("${ai.stream-enabled:true}")
    private boolean streamEnabled;

    @Value("${ai.model:}")
    private String primaryModel;

    @Value("${ai.fallback-models:}")
    private String fallbackModels;

    @Value("${ai.channel-name:AI 助手}")
    private String channelName;

    @Operation(summary = "可用模型（只返回名称，密钥不出服务端）")
    @GetMapping("/options")
    @PreAuthorize("hasAuthority('dashboard:view')")
    public Result<Map<String, Object>> options() {
        List<String> models = new ArrayList<>();
        models.add("auto");
        if (hasText(primaryModel)) models.add(primaryModel.trim());
        if (hasText(fallbackModels)) {
            for (String m : fallbackModels.split(",")) {
                String s = m.trim();
                if (!s.isEmpty() && !models.contains(s)) models.add(s);
            }
        }
        Map<String, Object> data = new HashMap<>();
        data.put("default", "auto");
        data.put("models", models);
        data.put("channel", channelName);
        data.put("stream", streamEnabled);
        return Result.success(data);
    }

    @Operation(summary = "AI 对话（非流式）")
    @PostMapping("/chat")
    @PreAuthorize("hasAuthority('dashboard:view')")
    public Result<Map<String, Object>> chat(@RequestBody Map<String, Object> body) {
        String message = str(body.get("message"));
        if (message.isEmpty()) return Result.error("消息不能为空");
        if (message.length() > MAX_MESSAGE) message = message.substring(0, MAX_MESSAGE);

        LoginUser user = SecurityUtils.getLoginUser();
        Map<String, Object> ctx = contextService.build(message, user, str(body.get("page")));
        List<Map<String, Object>> messages = buildMessages(ctx.get("systemPrompt"), body.get("history"), message);
        try {
            String reply = ai.chat(messages);
            Map<String, Object> data = new HashMap<>();
            data.put("reply", reply);
            data.put("sources", ctx.getOrDefault("sources", List.of()));
            return Result.success(data);
        } catch (Exception e) {
            return Result.error(friendly(e));
        }
    }

    @Operation(summary = "AI 对话（SSE 流式，五事件协议）")
    @PostMapping("/chat/stream")
    @PreAuthorize("hasAuthority('dashboard:view')")
    public SseEmitter chatStream(@RequestBody Map<String, Object> body) {
        SseEmitter emitter = new SseEmitter(120_000L);
        String message = str(body.get("message"));
        if (message.isEmpty()) {
            send(emitter, "error", "消息不能为空");
            emitter.complete();
            return emitter;
        }
        if (message.length() > MAX_MESSAGE) message = message.substring(0, MAX_MESSAGE);

        LoginUser user = SecurityUtils.getLoginUser();
        Map<String, Object> ctx = contextService.build(message, user, str(body.get("page")));
        List<Map<String, Object>> messages = buildMessages(ctx.get("systemPrompt"), body.get("history"), message);

        // meta 必须先于正文下发，前端可在首个 delta 前渲染来源
        Map<String, Object> meta = new HashMap<>();
        meta.put("sources", ctx.getOrDefault("sources", List.of()));
        meta.put("channel", channelName);
        send(emitter, "meta", toJson(meta));

        new Thread(() -> {
            try {
                if (streamEnabled) {
                    ai.chatStream(messages, new OpenAiChatService.DeltaListener() {
                        @Override public void onDelta(String chunk) { send(emitter, "delta", chunk); }
                        @Override public void onReasoning(String chunk) { send(emitter, "reasoning", chunk); }
                    });
                } else {
                    // 免费网关不支持 SSE：仍走五事件协议，一次性下发全文
                    String reply = ai.chat(messages);
                    if (reply != null && !reply.isEmpty()) send(emitter, "delta", reply);
                }
                send(emitter, "done", "ok");
                emitter.complete();
            } catch (Exception e) {
                send(emitter, "error", friendly(e));
                emitter.complete();
            }
        }, "ai-chat-stream").start();
        return emitter;
    }

    /** 组装 [system, ...history, user]；history 只接受标准 {role, content}，最多 16 轮 */
    private List<Map<String, Object>> buildMessages(Object systemObj, Object historyObj, String userMessage) {
        String system = systemObj == null ? "你是智慧园区网络运维工单系统的 AI 助手。" : String.valueOf(systemObj);
        List<Map<String, Object>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", system));
        if (historyObj instanceof List<?> list) {
            for (Object o : list) {
                if (!(o instanceof Map<?, ?> m)) continue;
                String role = str(m.get("role"));
                String content = str(m.get("content"));
                if ((role.equals("user") || role.equals("assistant")) && !content.isEmpty()) {
                    // 必须是 {role, content} 两个键，不能写成 Map.of(role, content)
                    messages.add(Map.of("role", role, "content", content));
                }
            }
        }
        while (messages.size() > MAX_HISTORY) messages.remove(1);   // 保留 system 在 0
        messages.add(Map.of("role", "user", "content", userMessage));
        return messages;
    }

    /** Spring 输出的是 event:delta（冒号后无空格） */
    private void send(SseEmitter emitter, String name, String data) {
        try {
            emitter.send(SseEmitter.event().name(name).data(data == null ? "" : data));
        } catch (Exception ignored) { /* 客户端已断开 */ }
    }

    private String toJson(Object o) {
        try { return om.writeValueAsString(o); }
        catch (Exception e) { return "{\"sources\":[]}"; }
    }

    private static String friendly(Exception e) {
        String msg = e.getMessage() == null ? "AI 服务异常" : e.getMessage();
        if (msg.startsWith("AI_OVERLOAD") || msg.contains("AI 服务繁忙")) return "AI 服务繁忙，请稍后再试";
        if (msg.startsWith("STREAM_BROKEN")) return "回答中断，请重试";
        if (msg.contains("401") || msg.contains("403")) return "AI 通道鉴权失败，请检查 ai.api-key 配置";
        return msg;
    }

    private static String str(Object o) { return o == null ? "" : o.toString().trim(); }

    private static boolean hasText(String s) { return s != null && !s.isBlank(); }
}
