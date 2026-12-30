package com.canteen.interceptor;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TraceIdInterceptorTest {

    private final TraceIdInterceptor interceptor = new TraceIdInterceptor();

    @AfterEach
    void tearDown() {
        MDC.clear();
    }

    @Test
    void preHandle_shouldWriteTraceIdToMdcHeaderAndAttribute() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/user/dish/list");
        MockHttpServletResponse response = new MockHttpServletResponse();

        boolean pass = interceptor.preHandle(request, response, new Object());

        assertTrue(pass);
        String traceId = MDC.get(TraceIdInterceptor.TRACE_ID);
        assertNotNull(traceId);
        assertTrue(traceId.matches("[0-9a-f]{32}"));
        assertEquals(traceId, response.getHeader(TraceIdInterceptor.TRACE_ID_HEADER));
        assertEquals(traceId, request.getAttribute(TraceIdInterceptor.TRACE_ID_ATTRIBUTE));
    }

    @Test
    void afterCompletion_shouldClearTraceIdFromMdc() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/admin/order/confirm");
        MockHttpServletResponse response = new MockHttpServletResponse();
        interceptor.preHandle(request, response, new Object());

        interceptor.afterCompletion(request, response, new Object(), null);

        assertNull(MDC.get(TraceIdInterceptor.TRACE_ID));
    }

    @Test
    void preHandle_shouldGenerateUniqueTraceIdForEachRequest() throws Exception {
        MockHttpServletRequest first = new MockHttpServletRequest("GET", "/user/dish/list");
        MockHttpServletRequest second = new MockHttpServletRequest("GET", "/user/dish/list");
        MockHttpServletResponse response = new MockHttpServletResponse();

        interceptor.preHandle(first, response, new Object());
        String firstTraceId = (String) first.getAttribute(TraceIdInterceptor.TRACE_ID_ATTRIBUTE);
        interceptor.preHandle(second, response, new Object());
        String secondTraceId = (String) second.getAttribute(TraceIdInterceptor.TRACE_ID_ATTRIBUTE);

        assertNotNull(firstTraceId);
        assertNotNull(secondTraceId);
        assertNotEquals(firstTraceId, secondTraceId);
    }
}
