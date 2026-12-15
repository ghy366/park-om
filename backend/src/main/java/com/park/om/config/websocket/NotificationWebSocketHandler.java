package com.park.om.config.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.park.om.entity.NotificationMessage;
import com.park.om.mapper.NotificationMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArraySet;

/**
 * 原生 WebSocket 通知通道。
 *
 * 安全：连接身份由 JwtHandshakeInterceptor 绑定，服务端只向绑定 userId 推消息；
 *      客户端发 SUBSCRIBE 指定他人 userId 时一律返回 403，绝不转发他人消息。
 * 可靠：DB 是消息唯一可靠来源；断线后客户端发 PULL(lastId) 由本类从库里增量补发。
 * 隔离：推送失败只记日志并剔除失效 session，绝不影响告警/通知入库。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationWebSocketHandler extends TextWebSocketHandler {

    private final ObjectMapper objectMapper;
    private final NotificationMapper notificationMapper;
    private final Map<Long, CopyOnWriteArraySet<WebSocketSession>> userSessions = new ConcurrentHashMap<>();
    private final Map<String, Long> sessionOwner = new ConcurrentHashMap<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        Long userId = userIdOf(session);
        if (userId == null) {
            closeQuietly(session);
            return;
        }
        userSessions.computeIfAbsent(userId, k -> new CopyOnWriteArraySet<>()).add(session);
        sessionOwner.put(session.getId(), userId);
        log.info("[WS] 用户 {} 已连接，当前在线会话 {}", userId, userSessions.size());
        sendQuietly(session, Map.of(
                "type", "CONNECTED",
                "userId", userId,
                "unread", notificationMapper.countUnread(userId),
                "message", "实时通知已连接"));
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        Long userId = userIdOf(session);
        if (userId == null) { closeQuietly(session); return; }
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> body = objectMapper.readValue(message.getPayload(), Map.class);
            String type = String.valueOf(body.getOrDefault("type", ""));
            switch (type) {
                case "PING" -> sendQuietly(session, Map.of("type", "PONG", "time", System.currentTimeMillis()));
                case "SUBSCRIBE" -> {
                    Object target = body.get("userId");
                    String targetStr = target == null ? "" : String.valueOf(target);
                    if (!targetStr.equals(String.valueOf(userId))) {
                        log.warn("[WS] 用户 {} 尝试订阅他人消息 {}，已拒绝", userId, targetStr);
                        sendQuietly(session, Map.of("type", "ERROR", "code", 403,
                                "message", "不能订阅其他用户的消息"));
                    } else {
                        sendQuietly(session, Map.of("type", "SUBSCRIBED", "userId", userId));
                    }
                }
                case "PULL" -> {
                    long lastId = body.get("lastId") instanceof Number n ? n.longValue() : 0L;
                    List<NotificationMessage> list = notificationMapper.selectAfter(userId, lastId);
                    sendQuietly(session, Map.of("type", "REPLAY", "data", list, "count", list.size()));
                    log.info("[WS] 用户 {} 断线补拉 {} 条消息（lastId={}）", userId, list.size(), lastId);
                }
                default -> sendQuietly(session, Map.of("type", "ERROR", "code", 400,
                        "message", "不支持的消息类型: " + type));
            }
        } catch (Exception e) {
            log.warn("[WS] 消息解析失败：{}", e.getMessage());
            sendQuietly(session, Map.of("type", "ERROR", "code", 400, "message", "消息格式错误"));
        }
    }

    /** 按用户 ID 推送；无在线连接是正常情况，消息仍在 DB 中 */
    public int pushToUser(Long userId, Map<String, Object> payload) {
        Set<WebSocketSession> sessions = userSessions.get(userId);
        if (sessions == null || sessions.isEmpty()) return 0;
        int ok = 0;
        for (WebSocketSession s : sessions) {
            if (s.isOpen() && sendQuietly(s, payload)) ok++;
            else removeSession(s);
        }
        return ok;
    }

    public boolean isOnline(Long userId) {
        Set<WebSocketSession> s = userSessions.get(userId);
        return s != null && !s.isEmpty();
    }

    public int onlineUserCount() { return userSessions.size(); }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        Long userId = sessionOwner.remove(session.getId());
        if (userId != null) {
            Set<WebSocketSession> set = userSessions.get(userId);
            if (set != null) {
                set.remove(session);
                if (set.isEmpty()) userSessions.remove(userId);
            }
        }
        log.info("[WS] 连接关闭 {}，原因 {}", session.getId(), status.getReason());
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        log.warn("[WS] 传输异常 {}：{}", session.getId(), exception.getMessage());
        removeSession(session);
    }

    private void removeSession(WebSocketSession session) {
        Long userId = sessionOwner.remove(session.getId());
        if (userId != null) {
            Set<WebSocketSession> set = userSessions.get(userId);
            if (set != null) { set.remove(session); if (set.isEmpty()) userSessions.remove(userId); }
        }
        closeQuietly(session);
    }

    private Long userIdOf(WebSocketSession session) {
        Object v = session.getAttributes().get("userId");
        return v instanceof Number n ? n.longValue() : null;
    }

    private boolean sendQuietly(WebSocketSession session, Map<String, Object> payload) {
        try {
            synchronized (session) {
                if (!session.isOpen()) return false;
                session.sendMessage(new TextMessage(objectMapper.writeValueAsString(payload)));
            }
            return true;
        } catch (Exception e) {
            log.warn("[WS] 推送失败（不影响入库）：{}", e.getMessage());
            return false;
        }
    }

    private void closeQuietly(WebSocketSession session) {
        try { session.close(); } catch (Exception ignored) { }
    }
}
