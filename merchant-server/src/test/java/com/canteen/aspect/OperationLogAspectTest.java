package com.canteen.aspect;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.canteen.annotation.OperationLog;
import com.canteen.context.BaseContext;
import com.canteen.controller.admin.DishController;
import com.canteen.result.Result;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OperationLogAspectTest {

    private final OperationLogAspect aspect = new OperationLogAspect();
    private Logger logger;
    private ListAppender<ILoggingEvent> appender;

    @BeforeEach
    void setUp() {
        logger = (Logger) LoggerFactory.getLogger(OperationLogAspect.class);
        appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
    }

    @AfterEach
    void tearDown() {
        logger.detachAppender(appender);
        appender.stop();
        BaseContext.removeCurrentId();
    }

    @Test
    void around_shouldLogOperatorMethodCostAndSuccessSummary() throws Throwable {
        BaseContext.setCurrentId(99L);
        Result<?> expected = Result.success();
        ProceedingJoinPoint joinPoint = mockJoinPoint("add");
        when(joinPoint.proceed()).thenReturn(expected);

        Object result = aspect.around(joinPoint);

        assertSame(expected, result);
        assertEquals(1, appender.list.size());
        ILoggingEvent event = appender.list.get(0);
        assertEquals(Level.INFO, event.getLevel());
        String message = event.getFormattedMessage();
        assertTrue(message.contains("操作人=99"));
        assertTrue(message.contains("操作=新增菜品"));
        assertTrue(message.contains("DishController#add"));
        assertTrue(message.contains("耗时="));
        assertTrue(message.contains("结果=成功(code=1)"));
    }

    @Test
    void around_shouldLogFailureAndRethrow() throws Throwable {
        BaseContext.setCurrentId(7L);
        ProceedingJoinPoint joinPoint = mockJoinPoint("update");
        when(joinPoint.proceed()).thenThrow(new IllegalStateException("菜品不存在"));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> aspect.around(joinPoint));

        assertEquals("菜品不存在", ex.getMessage());
        assertEquals(1, appender.list.size());
        ILoggingEvent event = appender.list.get(0);
        assertEquals(Level.WARN, event.getLevel());
        String message = event.getFormattedMessage();
        assertTrue(message.contains("操作人=7"));
        assertTrue(message.contains("操作=修改菜品"));
        assertTrue(message.contains("结果=失败(菜品不存在)"));
    }

    @Test
    void around_shouldLogNullOperatorAndNullResult() throws Throwable {
        ProceedingJoinPoint joinPoint = mockJoinPoint("test");
        when(joinPoint.proceed()).thenReturn(null);

        Object result = aspect.around(joinPoint);

        assertEquals(null, result);
        String message = appender.list.get(0).getFormattedMessage();
        assertTrue(message.contains("操作人=null"));
        assertTrue(message.contains("结果=成功(无返回值)"));
    }

    private ProceedingJoinPoint mockJoinPoint(String methodName) throws NoSuchMethodException {
        Method sampleMethod = SampleController.class.getMethod(methodName);
        MethodSignature signature = mock(MethodSignature.class);
        when(signature.getMethod()).thenReturn(sampleMethod);
        when(signature.getDeclaringType()).thenReturn((Class) DishController.class);
        when(signature.getName()).thenReturn(methodName);
        ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);
        when(joinPoint.getSignature()).thenReturn(signature);
        return joinPoint;
    }

    static class SampleController {
        @OperationLog("新增菜品")
        public void add() {
        }

        @OperationLog("修改菜品")
        public void update() {
        }

        public void test() {
        }
    }
}
