package com.park.om.security;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Token 失效服务（登出黑名单 + 用户级批量失效）
 * <p>
 * 单机内存实现，接口已抽象，多实例部署时可平滑替换为 Redis：
 * key = jwt:black:{jti}、jwt:invalid:{userId}，保留 TTL 即可，业务无需改动。
 */
@Slf4j
@Service
public class TokenBlacklistService {

    /** 已登出的 Token：jti -> 过期时间戳(ms) */
    private final Map<String, Long> revokedTokens = new ConcurrentHashMap<>();

    /** 用户级失效时间点：userId -> 该时间之前签发的 Token 全部无效（改密、禁用、删除时使用） */
    private final Map<Long, Long> userInvalidBefore = new ConcurrentHashMap<>();

    /**
     * 将 Token 加入黑名单（登出）
     */
    public void revoke(String jti, Date expiration) {
        if (jti == null) {
            return;
        }
        long expireAt = expiration != null ? expiration.getTime() : System.currentTimeMillis() + 86_400_000L;
        revokedTokens.put(jti, expireAt);
    }

    public boolean isRevoked(String jti) {
        if (jti == null) {
            return false;
        }
        Long expireAt = revokedTokens.get(jti);
        if (expireAt == null) {
            return false;
        }
        if (expireAt < System.currentTimeMillis()) {
            revokedTokens.remove(jti);
            return false;
        }
        return true;
    }

    /**
     * 使某用户的全部历史 Token 失效（修改密码、禁用、删除用户时调用）
     */
    public void invalidateUser(Long userId) {
        if (userId != null) {
            userInvalidBefore.put(userId, System.currentTimeMillis());
        }
    }

    /**
     * 判断 Token 签发时间是否早于用户失效时间点
     */
    public boolean isInvalidated(Long userId, long issuedAtMillis) {
        if (userId == null) {
            return false;
        }
        Long invalidBefore = userInvalidBefore.get(userId);
        return invalidBefore != null && issuedAtMillis < invalidBefore;
    }

    /**
     * 每 10 分钟清理一次已自然过期的记录，防止内存膨胀
     */
    @Scheduled(fixedDelay = 600_000L)
    public void cleanExpired() {
        long now = System.currentTimeMillis();
        int before = revokedTokens.size();
        revokedTokens.entrySet().removeIf(e -> e.getValue() < now);
        // 用户失效记录只保留最近 7 天
        userInvalidBefore.entrySet().removeIf(e -> e.getValue() < now - 7 * 86_400_000L);
        int removed = before - revokedTokens.size();
        if (removed > 0) {
            log.debug("清理已过期 Token 黑名单 {} 条", removed);
        }
    }
}
