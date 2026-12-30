package com.canteen.aspect;

import com.canteen.annotation.OperationLog;
import com.canteen.context.BaseContext;
import com.canteen.result.Result;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;

@Aspect
@Component
@Slf4j
public class OperationLogAspect {

    @Pointcut("@annotation(com.canteen.annotation.OperationLog)")
    public void operationLogPointCut() {
    }

    @Around("operationLogPointCut()")
    public Object around(ProceedingJoinPoint joinPoint) throws Throwable {
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        OperationLog operationLog = signature.getMethod().getAnnotation(OperationLog.class);
        String action = operationLog == null ? "" : operationLog.value();
        String method = signature.getDeclaringType().getSimpleName() + "#" + signature.getName();
        Long operator = BaseContext.getCurrentId();
        long start = System.currentTimeMillis();
        try {
            Object result = joinPoint.proceed();
            long cost = System.currentTimeMillis() - start;
            log.info("操作日志：操作人={} 操作={} 方法={} 耗时={}ms 结果=成功({})",
                    operator, action, method, cost, summary(result));
            return result;
        } catch (Throwable ex) {
            long cost = System.currentTimeMillis() - start;
            log.warn("操作日志：操作人={} 操作={} 方法={} 耗时={}ms 结果=失败({})",
                    operator, action, method, cost, ex.getMessage());
            throw ex;
        }
    }

    private String summary(Object result) {
        if (result instanceof Result) {
            Result<?> resultObj = (Result<?>) result;
            return resultObj.getMsg() == null
                    ? "code=" + resultObj.getCode()
                    : "code=" + resultObj.getCode() + ", msg=" + resultObj.getMsg();
        }
        return result == null ? "无返回值" : result.getClass().getSimpleName();
    }
}
