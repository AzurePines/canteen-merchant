package com.canteen.service.impl;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.util.DigestUtils;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TokenBlacklistServiceImplTest {

    @Mock
    private RedisTemplate redisTemplate;
    @Mock
    private ValueOperations valueOperations;

    @InjectMocks
    private TokenBlacklistServiceImpl tokenBlacklistService;

    @Test
    void blacklist_shouldStoreMd5KeyWithRemainingTtl() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        String token = "header.payload.signature";
        Date expiration = new Date(System.currentTimeMillis() + 60_000);

        tokenBlacklistService.blacklist(token, expiration);

        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Long> ttlCaptor = ArgumentCaptor.forClass(Long.class);
        verify(valueOperations).set(keyCaptor.capture(), eq("1"), ttlCaptor.capture(), eq(TimeUnit.MILLISECONDS));
        String expectedKey = "jwt:blacklist:" + DigestUtils.md5DigestAsHex(token.getBytes(StandardCharsets.UTF_8));
        assertEquals(expectedKey, keyCaptor.getValue());
        assertFalse(keyCaptor.getValue().contains(token));
        assertTrue(ttlCaptor.getValue() > 0 && ttlCaptor.getValue() <= 60_000);
    }

    @Test
    void blacklist_shouldSkipExpiredToken() {
        tokenBlacklistService.blacklist("token", new Date(System.currentTimeMillis() - 1000));

        verifyNoInteractions(redisTemplate);
    }

    @Test
    void blacklist_shouldSkipBlankTokenOrNullExpiration() {
        tokenBlacklistService.blacklist(null, new Date(System.currentTimeMillis() + 60_000));
        tokenBlacklistService.blacklist("", new Date(System.currentTimeMillis() + 60_000));
        tokenBlacklistService.blacklist("token", null);

        verifyNoInteractions(redisTemplate);
    }

    @Test
    void isBlacklisted_shouldReturnTrueWhenKeyExists() {
        String token = "token-abc";
        when(redisTemplate.hasKey("jwt:blacklist:" + DigestUtils.md5DigestAsHex(token.getBytes(StandardCharsets.UTF_8))))
                .thenReturn(true);

        assertTrue(tokenBlacklistService.isBlacklisted(token));
    }

    @Test
    void isBlacklisted_shouldReturnFalseWhenKeyAbsentOrTokenBlank() {
        when(redisTemplate.hasKey(anyString())).thenReturn(false);

        assertFalse(tokenBlacklistService.isBlacklisted("token-abc"));
        assertFalse(tokenBlacklistService.isBlacklisted(null));
        assertFalse(tokenBlacklistService.isBlacklisted(""));
    }

    @Test
    void isBlacklisted_shouldDegradeToPassWhenRedisThrows() {
        when(redisTemplate.hasKey(anyString())).thenThrow(new RuntimeException("redis down"));

        assertFalse(tokenBlacklistService.isBlacklisted("token-abc"));
    }
}
