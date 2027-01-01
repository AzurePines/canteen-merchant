package com.canteen.interceptor;

import com.canteen.constant.JwtClaimsConstant;
import com.canteen.context.BaseContext;
import com.canteen.properties.JwtProperties;
import com.canteen.service.TokenBlacklistService;
import com.canteen.utils.JwtUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.method.HandlerMethod;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

/**
 * 管理端与用户端拦截器的令牌校验和上下文清理测试
 */
class JwtTokenInterceptorTest {

    private static final String ADMIN_SECRET = "canteen-admin-secret";
    private static final String USER_SECRET = "canteen-user-secret";

    private JwtTokenAdminInterceptor adminInterceptor;
    private JwtTokenUserInterceptor userInterceptor;
    private HandlerMethod handlerMethod;

    @BeforeEach
    void setUp() throws Exception {
        JwtProperties properties = new JwtProperties();
        properties.setAdminSecretKey(ADMIN_SECRET);
        properties.setAdminTokenName("token");
        properties.setUserSecretKey(USER_SECRET);
        properties.setUserTokenName("authentication");

        TokenBlacklistService tokenBlacklistService = mock(TokenBlacklistService.class);
        adminInterceptor = new JwtTokenAdminInterceptor();
        ReflectionTestUtils.setField(adminInterceptor, "jwtProperties", properties);
        ReflectionTestUtils.setField(adminInterceptor, "tokenBlacklistService", tokenBlacklistService);
        userInterceptor = new JwtTokenUserInterceptor();
        ReflectionTestUtils.setField(userInterceptor, "jwtProperties", properties);
        ReflectionTestUtils.setField(userInterceptor, "tokenBlacklistService", tokenBlacklistService);

        handlerMethod = new HandlerMethod(new Object(), Object.class.getMethod("toString"));
        BaseContext.removeCurrentId();
    }

    @AfterEach
    void tearDown() {
        BaseContext.removeCurrentId();
    }

    @Test
    void adminInterceptor_shouldSetCurrentIdAndClearAfterCompletion() throws Exception {
        Map<String, Object> claims = new HashMap<>();
        claims.put(JwtClaimsConstant.EMP_ID, 7);
        String token = JwtUtil.createJWT(ADMIN_SECRET, 60_000, claims);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("token", token);
        MockHttpServletResponse response = new MockHttpServletResponse();

        boolean pass = adminInterceptor.preHandle(request, response, handlerMethod);
        assertTrue(pass);
        assertEquals(7L, BaseContext.getCurrentId());

        adminInterceptor.afterCompletion(request, response, handlerMethod, null);
        assertNull(BaseContext.getCurrentId());
    }

    @Test
    void adminInterceptor_shouldRejectTokenSignedByUserSecret() throws Exception {
        Map<String, Object> claims = new HashMap<>();
        claims.put(JwtClaimsConstant.EMP_ID, 7);
        String token = JwtUtil.createJWT(USER_SECRET, 60_000, claims);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("token", token);
        MockHttpServletResponse response = new MockHttpServletResponse();

        boolean pass = adminInterceptor.preHandle(request, response, handlerMethod);
        assertFalse(pass);
        assertEquals(401, response.getStatus());
        assertNull(BaseContext.getCurrentId());
    }

    @Test
    void userInterceptor_shouldSetUserIdAndIgnoreNonHandlerMethod() throws Exception {
        Map<String, Object> claims = new HashMap<>();
        claims.put(JwtClaimsConstant.USER_ID, 11);
        String token = JwtUtil.createJWT(USER_SECRET, 60_000, claims);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("authentication", token);
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertTrue(userInterceptor.preHandle(request, response, new Object()));
        assertNull(BaseContext.getCurrentId());

        assertTrue(userInterceptor.preHandle(request, response, handlerMethod));
        assertEquals(11L, BaseContext.getCurrentId());
    }
}
