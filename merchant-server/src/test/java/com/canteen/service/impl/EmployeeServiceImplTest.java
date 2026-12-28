package com.canteen.service.impl;

import com.canteen.constant.MessageConstant;
import com.canteen.dto.EmployeeLoginDTO;
import com.canteen.entity.Employee;
import com.canteen.exception.AccountLockedException;
import com.canteen.exception.AccountNotFoundException;
import com.canteen.exception.PasswordErrorException;
import com.canteen.mapper.EmployeeMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.util.DigestUtils;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmployeeServiceImplTest {

    private static final String USERNAME = "admin";
    private static final String FAIL_KEY = "login:fail:" + USERNAME;
    private static final String RAW_PASSWORD = "123456";

    @Mock
    private EmployeeMapper employeeMapper;
    @Mock
    private RedisTemplate redisTemplate;
    @Mock
    private ValueOperations valueOperations;

    @InjectMocks
    private EmployeeServiceImpl employeeService;

    private EmployeeLoginDTO loginDTO;

    @BeforeEach
    void setUp() {
        loginDTO = new EmployeeLoginDTO();
        loginDTO.setUsername(USERNAME);
        loginDTO.setPassword(RAW_PASSWORD);
    }

    private Employee employee(String password, Integer status) {
        Employee employee = new Employee();
        employee.setId(1L);
        employee.setUsername(USERNAME);
        employee.setPassword(password);
        employee.setStatus(status);
        return employee;
    }

    @Test
    void login_shouldRejectWhenFailCountReachedLimit() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(FAIL_KEY)).thenReturn(5);

        AccountLockedException ex = assertThrows(AccountLockedException.class,
                () -> employeeService.login(loginDTO));

        assertEquals(MessageConstant.LOGIN_LOCKED, ex.getMessage());
        verifyNoInteractions(employeeMapper);
        verify(valueOperations, never()).set(anyString(), anyString(), anyLong(), any());
    }

    @Test
    void login_shouldThrowWhenAccountNotFound() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(FAIL_KEY)).thenReturn(null);
        when(employeeMapper.getByUsername(USERNAME)).thenReturn(null);

        AccountNotFoundException ex = assertThrows(AccountNotFoundException.class,
                () -> employeeService.login(loginDTO));

        assertEquals(MessageConstant.ACCOUNT_NOT_FOUND, ex.getMessage());
        verify(valueOperations, never()).set(anyString(), any(), anyLong(), any());
    }

    @Test
    void login_shouldIncreaseFailCountWhenPasswordError() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(FAIL_KEY)).thenReturn(null);
        when(employeeMapper.getByUsername(USERNAME)).thenReturn(employee("other-password", 1));

        PasswordErrorException ex = assertThrows(PasswordErrorException.class,
                () -> employeeService.login(loginDTO));

        assertEquals(MessageConstant.PASSWORD_ERROR, ex.getMessage());
        verify(valueOperations).set(FAIL_KEY, 1, 15L, TimeUnit.MINUTES);
    }

    @Test
    void login_shouldLockOnFifthConsecutiveFailure() {
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(FAIL_KEY)).thenReturn(4);
        when(employeeMapper.getByUsername(USERNAME)).thenReturn(employee("other-password", 1));

        AccountLockedException ex = assertThrows(AccountLockedException.class,
                () -> employeeService.login(loginDTO));

        assertEquals(MessageConstant.LOGIN_LOCKED, ex.getMessage());
        verify(valueOperations).set(FAIL_KEY, 5, 15L, TimeUnit.MINUTES);
    }

    @Test
    void login_shouldClearFailCountWhenLoginSuccess() {
        String encoded = DigestUtils.md5DigestAsHex(RAW_PASSWORD.getBytes());
        Employee employee = employee(encoded, 1);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(FAIL_KEY)).thenReturn(2);
        when(employeeMapper.getByUsername(USERNAME)).thenReturn(employee);

        Employee result = employeeService.login(loginDTO);

        assertEquals(1L, result.getId());
        verify(redisTemplate).delete(FAIL_KEY);
    }

    @Test
    void login_shouldRejectDisabledAccountWithoutClearingFailCount() {
        String encoded = DigestUtils.md5DigestAsHex(RAW_PASSWORD.getBytes());
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(FAIL_KEY)).thenReturn(null);
        when(employeeMapper.getByUsername(USERNAME)).thenReturn(employee(encoded, 0));

        AccountLockedException ex = assertThrows(AccountLockedException.class,
                () -> employeeService.login(loginDTO));

        assertEquals(MessageConstant.ACCOUNT_LOCKED, ex.getMessage());
        verify(redisTemplate, never()).delete(FAIL_KEY);
    }
}
