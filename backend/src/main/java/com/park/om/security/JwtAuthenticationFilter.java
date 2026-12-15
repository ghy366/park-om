package com.park.om.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.park.om.common.Result;
import com.park.om.common.ResultCode;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JWT 认证过滤器：解析请求头 Token -> 校验 -> 写入 SecurityContext
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtUtils jwtUtils;
    private final TokenBlacklistService tokenBlacklistService;
    private final UserDetailsServiceImpl userDetailsService;
    private final ObjectMapper objectMapper;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String token = jwtUtils.resolveToken(request);
        if (!StringUtils.hasText(token)) {
            chain.doFilter(request, response);
            return;
        }

        try {
            Claims claims = jwtUtils.parse(token);
            String jti = claims.getId();
            if (tokenBlacklistService.isRevoked(jti)) {
                writeError(response, ResultCode.TOKEN_INVALID.getCode(), "登录凭证已失效，请重新登录");
                return;
            }

            Long userId = Long.valueOf(claims.getSubject());
            Date issuedAt = claims.getIssuedAt();
            Object issuedMillis = claims.get(JwtUtils.CLAIM_ISSUED_MILLIS);
            long issuedAtMillis = issuedMillis instanceof Number number
                    ? number.longValue()
                    : (issuedAt == null ? 0L : issuedAt.getTime());
            if (tokenBlacklistService.isInvalidated(userId, issuedAtMillis)) {
                writeError(response, ResultCode.TOKEN_INVALID.getCode(), "登录状态已失效，请重新登录");
                return;
            }

            if (SecurityContextHolder.getContext().getAuthentication() == null) {
                LoginUser loginUser = userDetailsService.loadByUserId(userId);
                if (loginUser == null) {
                    writeError(response, ResultCode.TOKEN_INVALID.getCode(), "账号不存在或已被删除");
                    return;
                }
                if (!loginUser.isEnabled()) {
                    writeError(response, ResultCode.ACCOUNT_DISABLED.getCode(), ResultCode.ACCOUNT_DISABLED.getMessage());
                    return;
                }
                UsernamePasswordAuthenticationToken authentication =
                        new UsernamePasswordAuthenticationToken(loginUser, null, loginUser.getAuthorities());
                authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            }
        } catch (ExpiredJwtException e) {
            writeError(response, ResultCode.UNAUTHORIZED.getCode(), "登录已过期，请重新登录");
            return;
        } catch (JwtException | IllegalArgumentException e) {
            log.debug("JWT 校验失败: {}", e.getMessage());
            writeError(response, ResultCode.TOKEN_INVALID.getCode(), "登录凭证无效，请重新登录");
            return;
        }

        chain.doFilter(request, response);
    }

    /**
     * 登录接口与接口文档不经过过滤器，避免旧 Token 影响登录
     */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getServletPath();
        return "/auth/login".equals(path)
                || path.startsWith("/v3/api-docs")
                || path.startsWith("/swagger-ui")
                || path.startsWith("/webjars")
                || path.startsWith("/doc.html")
                || path.startsWith("/health");
    }

    private void writeError(HttpServletResponse response, int code, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(objectMapper.writeValueAsString(Result.error(code, message)));
    }
}
