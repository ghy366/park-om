package com.park.om.config.websocket;

import com.park.om.security.JwtUtils;
import com.park.om.security.LoginUser;
import com.park.om.security.TokenBlacklistService;
import com.park.om.security.UserDetailsServiceImpl;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Map;

/**
 * WebSocket 握手 JWT 鉴权。
 * 浏览器 WebSocket 不能自定义 Authorization header，因此 token 走 URL query。
 * 校验通过后把 userId / 角色写入 session attributes；后续所有订阅、推送都以
 * 这个绑定身份为准，客户端无法通过改参数订阅其他用户。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtHandshakeInterceptor implements HandshakeInterceptor {

    private final JwtUtils jwtUtils;
    private final TokenBlacklistService tokenBlacklistService;
    private final UserDetailsServiceImpl userDetailsService;

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler wsHandler, Map<String, Object> attributes) {
        String token = null;
        if (request instanceof ServletServerHttpRequest servletRequest) {
            token = servletRequest.getServletRequest().getParameter("token");
        }
        if (!StringUtils.hasText(token)) {
            log.warn("[WS] 握手拒绝：缺少 token");
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }
        try {
            Claims claims = jwtUtils.parse(token);
            if (tokenBlacklistService.isRevoked(claims.getId())) {
                response.setStatusCode(HttpStatus.UNAUTHORIZED);
                return false;
            }
            Long userId = Long.valueOf(claims.getSubject());
            Object issued = claims.get(JwtUtils.CLAIM_ISSUED_MILLIS);
            long issuedMillis = issued instanceof Number n ? n.longValue()
                    : (claims.getIssuedAt() == null ? 0L : claims.getIssuedAt().getTime());
            if (tokenBlacklistService.isInvalidated(userId, issuedMillis)) {
                response.setStatusCode(HttpStatus.UNAUTHORIZED);
                return false;
            }
            LoginUser user = userDetailsService.loadByUserId(userId);
            if (user == null || !user.isEnabled()) {
                response.setStatusCode(HttpStatus.UNAUTHORIZED);
                return false;
            }
            attributes.put("userId", userId);
            attributes.put("username", user.getUsername());
            attributes.put("realName", user.getRealName());
            attributes.put("roleCodes", user.getRoleCodes());
            attributes.put("permissions", user.getPermissions());
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            log.warn("[WS] 握手拒绝：JWT 无效 - {}", e.getMessage());
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                               WebSocketHandler wsHandler, Exception exception) {
        if (exception != null) {
            log.warn("[WS] 握手异常：{}", exception.getMessage());
        }
    }
}
