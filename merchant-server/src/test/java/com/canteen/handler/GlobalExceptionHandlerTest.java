package com.canteen.handler;

import com.canteen.result.Result;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void shouldReturnReadableMessageWhenBodyNotReadable() {
        Result result = handler.exceptionHandler(new HttpMessageNotReadableException("JSON parse error"));
        assertEquals(0, result.getCode());
        assertTrue(result.getMsg().contains("请求体格式错误"));
    }

    @Test
    void shouldTellMissingParameterName() {
        Result result = handler.exceptionHandler(new MissingServletRequestParameterException("id", "Long"));
        assertEquals(0, result.getCode());
        assertTrue(result.getMsg().contains("id"));
    }

    @Test
    void shouldTellTypeMismatchParameterName() {
        Result result = handler.exceptionHandler(new MethodArgumentTypeMismatchException("abc", Long.class, "id", null, null));
        assertEquals(0, result.getCode());
        assertTrue(result.getMsg().contains("id"));
    }

    @Test
    void shouldReturnFirstFieldErrorMessage() {
        BindingResult bindingResult = mock(BindingResult.class);
        FieldError fieldError = new FieldError("employeeLoginDTO", "username", "用户名不能为空");
        when(bindingResult.getFieldErrors()).thenReturn(Collections.singletonList(fieldError));

        Result result = handler.exceptionHandler(new MethodArgumentNotValidException(null, bindingResult));

        assertEquals(0, result.getCode());
        assertEquals("用户名不能为空", result.getMsg());
    }

    @Test
    void shouldTellUsernameDuplicateFriendly() {
        Result result = handler.exceptionHandler(new DuplicateKeyException(
                "Duplicate entry 'zhangsan' for key 'employee.idx_username'"));

        assertEquals(0, result.getCode());
        assertEquals("zhangsan账号已存在", result.getMsg());
    }

    @Test
    void shouldTellNameDuplicateFriendly() {
        Result result = handler.exceptionHandler(new DuplicateKeyException(
                "Duplicate entry '宫保鸡丁' for key 'dish.idx_dish_name'"));

        assertEquals(0, result.getCode());
        assertEquals("宫保鸡丁名称已存在", result.getMsg());
    }

    @Test
    void shouldReturnGenericMessageForUnknownDuplicateKey() {
        Result result = handler.exceptionHandler(new DuplicateKeyException(
                "Duplicate entry '1-2' for key 'PRIMARY'"));

        assertEquals(0, result.getCode());
        assertEquals("数据已存在，请勿重复提交", result.getMsg());
    }

    @Test
    void shouldReturnGenericMessageWhenDuplicateMessageUnparseable() {
        Result result = handler.exceptionHandler(new DuplicateKeyException("duplicate key value violates constraint"));

        assertEquals(0, result.getCode());
        assertEquals("数据已存在，请勿重复提交", result.getMsg());
    }

    @Test
    void shouldHideInternalErrorForUnknownException() {
        Result result = handler.exceptionHandler(new IllegalStateException("db connection lost"));
        assertEquals(0, result.getCode());
        assertEquals("系统繁忙，请稍后重试", result.getMsg());
    }
}
