package com.canteen.interceptor;

import com.canteen.constant.JwtClaimsConstant;
import com.canteen.context.BaseContext;
import com.canteen.controller.admin.EmployeeController;
import com.canteen.controller.user.UserController;
import com.canteen.properties.JwtProperties;
import com.canteen.service.TokenBlacklistService;
import com.canteen.service.impl.TokenBlacklistServiceImpl;
import com.canteen.utils.JwtUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.method.HandlerMethod;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 登出令牌黑名单：拦截器校验、Redis 异常降级、登出写入黑名单
 */
class JwtTokenBlacklistTest {

    private static final String ADMIN_SECRET = "canteen-admin-secret";
    private static final String USER_SECRET = "canteen-user-secret";

    private JwtProperties properties;
    private HandlerMethod handlerMethod;

    @BeforeEach
    void setUp() throws Exception {
        properties = new JwtProperties();
        properties.setAdminSecretKey(ADMIN_SECRET);
        properties.setAdminTokenName("token");
        properties.setUserSecretKey(USER_SECRET);
        properties.setUserTokenName("authentication");
        handlerMethod = new HandlerMethod(new Object(), Object.class.getMethod("toString"));
        BaseContext.removeCurrentId();
    }

    @AfterEach
    void tearDown() {
        BaseContext.removeCurrentId();
    }

    private String adminToken() {
        Map<String, Object> claims = new HashMap<>();
        claims.put(JwtClaimsConstant.EMP_ID, 7);
        return JwtUtil.createJWT(ADMIN_SECRET, 60_000, claims);
    }

    private String userToken() {
        Map<String, Object> claims = new HashMap<>();
        claims.put(JwtClaimsConstant.USER_ID, 11);
        return JwtUtil.createJWT(USER_SECRET, 60_000, claims);
    }

    @Test
    void adminInterceptor_shouldRejectBlacklistedToken() throws Exception {
        TokenBlacklistService blacklistService = mock(TokenBlacklistService.class);
        when(blacklistService.isBlacklisted(anyString())).thenReturn(true);
        JwtTokenAdminInterceptor interceptor = new JwtTokenAdminInterceptor();
        ReflectionTestUtils.setField(interceptor, "jwtProperties", properties);
        ReflectionTestUtils.setField(interceptor, "tokenBlacklistService", blacklistService);
        String token = adminToken();
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("token", token);
        MockHttpServletResponse response = new MockHttpServletResponse();

        boolean pass = interceptor.preHandle(request, response, handlerMethod);

        assertFalse(pass);
        assertEquals(401, response.getStatus());
        assertNull(BaseContext.getCurrentId());
        verify(blacklistService).isBlacklisted(token);
    }

    @Test
    void userInterceptor_shouldRejectBlacklistedToken() throws Exception {
        TokenBlacklistService blacklistService = mock(TokenBlacklistService.class);
        when(blacklistService.isBlacklisted(anyString())).thenReturn(true);
        JwtTokenUserInterceptor interceptor = new JwtTokenUserInterceptor();
        ReflectionTestUtils.setField(interceptor, "jwtProperties", properties);
        ReflectionTestUtils.setField(interceptor, "tokenBlacklistService", blacklistService);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("authentication", userToken());
        MockHttpServletResponse response = new MockHttpServletResponse();

        boolean pass = interceptor.preHandle(request, response, handlerMethod);

        assertFalse(pass);
        assertEquals(401, response.getStatus());
        assertNull(BaseContext.getCurrentId());
    }

    @Test
    void adminInterceptor_shouldDegradeToPassWhenRedisThrows() throws Exception {
        RedisTemplate redisTemplate = mock(RedisTemplate.class);
        when(redisTemplate.hasKey(anyString())).thenThrow(new RuntimeException("redis down"));
        TokenBlacklistServiceImpl blacklistService = new TokenBlacklistServiceImpl();
        ReflectionTestUtils.setField(blacklistService, "redisTemplate", redisTemplate);
        JwtTokenAdminInterceptor interceptor = new JwtTokenAdminInterceptor();
        ReflectionTestUtils.setField(interceptor, "jwtProperties", properties);
        ReflectionTestUtils.setField(interceptor, "tokenBlacklistService", blacklistService);
        String token = adminToken();
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("token", token);
        MockHttpServletResponse response = new MockHttpServletResponse();

        boolean pass = interceptor.preHandle(request, response, handlerMethod);

        assertTrue(pass);
        assertEquals(7L, BaseContext.getCurrentId());
    }

    @Test
    void employeeLogout_shouldBlacklistTokenByRemainingTtl() throws Exception {
        TokenBlacklistService blacklistService = mock(TokenBlacklistService.class);
        EmployeeController controller = new EmployeeController();
        ReflectionTestUtils.setField(controller, "jwtProperties", properties);
        ReflectionTestUtils.setField(controller, "tokenBlacklistService", blacklistService);
        String token = adminToken();
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("token", token);

        controller.logout(request);

        ArgumentCaptor<Date> expirationCaptor = ArgumentCaptor.forClass(Date.class);
        verify(blacklistService).blacklist(eq(token), expirationCaptor.capture());
        long remain = expirationCaptor.getValue().getTime() - System.currentTimeMillis();
        assertTrue(remain > 0 && remain <= 60_000);
    }

    @Test
    void userLogout_shouldBlacklistTokenByRemainingTtl() throws Exception {
        TokenBlacklistService blacklistService = mock(TokenBlacklistService.class);
        UserController controller = new UserController();
        ReflectionTestUtils.setField(controller, "jwtProperties", properties);
        ReflectionTestUtils.setField(controller, "tokenBlacklistService", blacklistService);
        String token = userToken();
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("authentication", token);

        controller.logout(request);

        verify(blacklistService).blacklist(eq(token), org.mockito.ArgumentMatchers.any(Date.class));
    }

    @Test
    void logout_shouldIgnoreWhenTokenMissing() {
        TokenBlacklistService blacklistService = mock(TokenBlacklistService.class);
        EmployeeController controller = new EmployeeController();
        ReflectionTestUtils.setField(controller, "jwtProperties", properties);
        ReflectionTestUtils.setField(controller, "tokenBlacklistService", blacklistService);

        controller.logout(new MockHttpServletRequest());

        verifyNoInteractions(blacklistService);
    }
}
