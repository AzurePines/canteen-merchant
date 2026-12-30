package com.canteen.interceptor;

import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * 记录接口请求耗时，超过阈值的慢请求打印 warn 日志
 */
@Component
@Slf4j
public class RequestCostInterceptor implements HandlerInterceptor {

    private static final String START_TIME_ATTRIBUTE = "requestStartTime";
    private static final long SLOW_THRESHOLD_MS = 500L;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        request.setAttribute(START_TIME_ATTRIBUTE, System.currentTimeMillis());
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) throws Exception {
        Object startTime = request.getAttribute(START_TIME_ATTRIBUTE);
        if (!(startTime instanceof Long)) {
            return;
        }
        long cost = System.currentTimeMillis() - (Long) startTime;
        String method = request.getMethod();
        String uri = request.getRequestURI();
        String traceId = MDC.get(TraceIdInterceptor.TRACE_ID);
        if (cost > SLOW_THRESHOLD_MS) {
            log.warn("慢请求：{} {} 耗时 {}ms traceId={}", method, uri, cost, traceId);
        } else {
            log.info("请求完成：{} {} 耗时 {}ms traceId={}", method, uri, cost, traceId);
        }
    }
}
