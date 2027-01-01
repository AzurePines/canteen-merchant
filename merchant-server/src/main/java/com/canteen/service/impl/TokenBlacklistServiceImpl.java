package com.canteen.service.impl;

import com.canteen.service.TokenBlacklistService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.DigestUtils;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.concurrent.TimeUnit;

/**
 * 基于 Redis 的令牌黑名单实现
 */
@Service
@Slf4j
public class TokenBlacklistServiceImpl implements TokenBlacklistService {

    private static final String BLACKLIST_KEY_PREFIX = "jwt:blacklist:";

    @Autowired
    private RedisTemplate redisTemplate;

    @Override
    public void blacklist(String token, Date expiration) {
        if (token == null || token.isEmpty() || expiration == null) {
            return;
        }
        long remainMillis = expiration.getTime() - System.currentTimeMillis();
        if (remainMillis <= 0) {
            //令牌已过期，无需再写入黑名单
            return;
        }
        redisTemplate.opsForValue().set(buildKey(token), "1", remainMillis, TimeUnit.MILLISECONDS);
    }

    @Override
    public boolean isBlacklisted(String token) {
        if (token == null || token.isEmpty()) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(buildKey(token)));
        } catch (Exception ex) {
            //Redis 异常时降级放行，避免登录态整体不可用，仅记录日志
            log.warn("Redis异常，跳过令牌黑名单校验：{}", ex.getMessage());
            return false;
        }
    }

    /**
     * 令牌较长，key 使用 MD5 摘要避免过长且不在 Redis 中明文存放令牌
     */
    private String buildKey(String token) {
        return BLACKLIST_KEY_PREFIX + DigestUtils.md5DigestAsHex(token.getBytes(StandardCharsets.UTF_8));
    }
}
