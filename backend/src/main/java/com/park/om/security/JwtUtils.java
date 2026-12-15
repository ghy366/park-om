package com.park.om.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.HttpServletRequest;
import lombok.Getter;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/**
 * JWT 工具类
 * 只把用户ID、用户名写入 Token，绝不放入密码等敏感信息。
 */
@Component
public class JwtUtils {

    private final JwtProperties properties;
    private final SecretKey secretKey;

    /** Token 中的用户名声明 */
    public static final String CLAIM_USERNAME = "username";

    /** Token 签发时间（毫秒），用于改密后精确失效旧 Token */
    public static final String CLAIM_ISSUED_MILLIS = "ts";

    @Getter
    private final long expireSeconds;

    @Getter
    private final long rememberExpireSeconds;

    public JwtUtils(JwtProperties properties) {
        this.properties = properties;
        String secret = properties.getSecret();
        if (!StringUtils.hasText(secret) || secret.trim().length() < 32) {
            throw new IllegalStateException(
                    "JWT 密钥未配置或长度不足 32 位。请通过环境变量 JWT_SECRET 或 application-local.yml 中的 park.jwt.secret 配置。");
        }
        this.secretKey = Keys.hmacShaKeyFor(secret.trim().getBytes(StandardCharsets.UTF_8));
        this.expireSeconds = properties.getExpireMinutes() * 60;
        this.rememberExpireSeconds = properties.getRememberExpireMinutes() * 60;
    }

    /**
     * 生成 Token
     *
     * @param user     登录用户
     * @param remember 是否记住登录（延长有效期）
     */
    public String generateToken(LoginUser user, boolean remember) {
        Instant now = Instant.now();
        long ttlMillis = (remember ? rememberExpireSeconds : expireSeconds) * 1000L;
        return Jwts.builder()
                .id(UUID.randomUUID().toString().replace("-", ""))
                .subject(String.valueOf(user.getUserId()))
                .claim(CLAIM_USERNAME, user.getUsername())
                .claim(CLAIM_ISSUED_MILLIS, now.toEpochMilli())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusMillis(ttlMillis)))
                .signWith(secretKey)
                .compact();
    }

    /**
     * 解析 Token，签名错误 / 过期会抛出 JwtException
     */
    public Claims parse(String token) throws JwtException {
        return Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public boolean isValid(String token) {
        try {
            parse(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * 从请求头中提取 Token
     */
    public String resolveToken(HttpServletRequest request) {
        String header = request.getHeader(properties.getHeader());
        if (!StringUtils.hasText(header)) {
            return null;
        }
        String prefix = properties.getPrefix();
        if (StringUtils.hasText(prefix) && header.startsWith(prefix)) {
            return header.substring(prefix.length()).trim();
        }
        // 兼容不带前缀的写法
        return header.trim();
    }

    public long getTtlSeconds(boolean remember) {
        return remember ? rememberExpireSeconds : expireSeconds;
    }
}
