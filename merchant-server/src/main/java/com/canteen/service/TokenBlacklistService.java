package com.canteen.service;

import java.util.Date;

/**
 * 令牌黑名单：登出后的令牌在剩余有效期内禁止再次使用
 */
public interface TokenBlacklistService {

    /**
     * 将令牌加入黑名单，过期时间为令牌自身过期时间
     */
    void blacklist(String token, Date expiration);

    /**
     * 判断令牌是否在黑名单中，Redis 异常时降级放行
     */
    boolean isBlacklisted(String token);
}
