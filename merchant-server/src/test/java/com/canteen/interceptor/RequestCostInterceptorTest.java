package com.canteen.interceptor;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RequestCostInterceptorTest {

    private static final String START_TIME_ATTRIBUTE = "requestStartTime";

    private RequestCostInterceptor interceptor;
    private Logger logger;
    private ListAppender<ILoggingEvent> appender;

    @BeforeEach
    void setUp() {
        interceptor = new RequestCostInterceptor();
        logger = (Logger) LoggerFactory.getLogger(RequestCostInterceptor.class);
        appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void tearDown() {
        logger.detachAppender(appender);
        appender.stop();
        MDC.clear();
    }

    @Test
    void preHandle_shouldRecordStartTime() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/user/dish/list");

        boolean pass = interceptor.preHandle(request, new MockHttpServletResponse(), new Object());

        assertTrue(pass);
        assertTrue(request.getAttribute(START_TIME_ATTRIBUTE) instanceof Long);
    }

    @Test
    void afterCompletion_shouldLogInfoForFastRequest() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/user/dish/list");
        request.setAttribute(START_TIME_ATTRIBUTE, System.currentTimeMillis());

        interceptor.afterCompletion(request, new MockHttpServletResponse(), new Object(), null);

        assertEquals(1, appender.list.size());
        ILoggingEvent event = appender.list.get(0);
        assertEquals(Level.INFO, event.getLevel());
        assertTrue(event.getFormattedMessage().contains("GET /user/dish/list"));
        assertTrue(event.getFormattedMessage().contains("请求完成"));
    }

    @Test
    void afterCompletion_shouldWarnForSlowRequest() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/admin/order/confirm");
        request.setAttribute(START_TIME_ATTRIBUTE, System.currentTimeMillis() - 600L);

        interceptor.afterCompletion(request, new MockHttpServletResponse(), new Object(), null);

        assertEquals(1, appender.list.size());
        ILoggingEvent event = appender.list.get(0);
        assertEquals(Level.WARN, event.getLevel());
        assertTrue(event.getFormattedMessage().contains("慢请求"));
        assertTrue(event.getFormattedMessage().contains("POST /admin/order/confirm"));
    }

    @Test
    void afterCompletion_shouldIncludeTraceIdInSlowLog() throws Exception {
        MDC.put(TraceIdInterceptor.TRACE_ID, "trace-abc");
        MockHttpServletRequest request = new MockHttpServletRequest("PUT", "/admin/order/cancel");
        request.setAttribute(START_TIME_ATTRIBUTE, System.currentTimeMillis() - 800L);

        interceptor.afterCompletion(request, new MockHttpServletResponse(), new Object(), null);

        assertEquals(1, appender.list.size());
        ILoggingEvent event = appender.list.get(0);
        assertEquals(Level.WARN, event.getLevel());
        assertTrue(event.getFormattedMessage().contains("慢请求"));
        assertTrue(event.getFormattedMessage().contains("traceId=trace-abc"));
    }

    @Test
    void afterCompletion_shouldIgnoreWhenStartTimeMissing() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/user/shop/status");

        interceptor.afterCompletion(request, new MockHttpServletResponse(), new Object(), null);

        assertTrue(appender.list.isEmpty());
    }
}
