package com.park.om.security;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * JWT 配置项
 * 密钥必须通过环境变量 JWT_SECRET 或本地配置文件 application-local.yml 提供，代码中不硬编码。
 */
@Data
@Component
@ConfigurationProperties(prefix = "park.jwt")
public class JwtProperties {

    /** 签名密钥（至少 32 位） */
    private String secret;

    /** 普通登录有效期（分钟） */
    private long expireMinutes = 720;

    /** 勾选「记住我」后的有效期（分钟），默认 7 天 */
    private long rememberExpireMinutes = 10080;

    /** 请求头名称 */
    private String header = "Authorization";

    /** Token 前缀 */
    private String prefix = "Bearer ";
}
