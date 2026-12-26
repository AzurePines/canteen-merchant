package com.canteen.validation;

import com.canteen.dto.EmployeeLoginDTO;
import com.canteen.dto.OrdersSubmitDTO;
import org.junit.jupiter.api.Test;

import javax.validation.ConstraintViolation;
import javax.validation.Validation;
import javax.validation.Validator;
import javax.validation.ValidatorFactory;
import java.math.BigDecimal;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DtoValidationTest {

    private final Validator validator;

    DtoValidationTest() {
        ValidatorFactory factory = Validation.buildDefaultValidatorFactory();
        this.validator = factory.getValidator();
    }

    @Test
    void employeeLoginShouldRequireUsernameAndPassword() {
        EmployeeLoginDTO dto = new EmployeeLoginDTO();
        dto.setUsername(" ");
        dto.setPassword("");

        Set<ConstraintViolation<EmployeeLoginDTO>> violations = validator.validate(dto);

        assertEquals(2, violations.size());
        assertTrue(violations.stream().anyMatch(v -> "用户名不能为空".equals(v.getMessage())));
        assertTrue(violations.stream().anyMatch(v -> "密码不能为空".equals(v.getMessage())));
    }

    @Test
    void ordersSubmitShouldRequireAddressAndPositiveAmount() {
        OrdersSubmitDTO missing = new OrdersSubmitDTO();
        assertEquals(2, validator.validate(missing).size());

        OrdersSubmitDTO zeroAmount = new OrdersSubmitDTO();
        zeroAmount.setAddressBookId(1L);
        zeroAmount.setAmount(BigDecimal.ZERO);
        Set<ConstraintViolation<OrdersSubmitDTO>> violations = validator.validate(zeroAmount);
        assertEquals(1, violations.size());
        assertEquals("订单金额必须大于0", violations.iterator().next().getMessage());

        OrdersSubmitDTO valid = new OrdersSubmitDTO();
        valid.setAddressBookId(1L);
        valid.setAmount(new BigDecimal("20.00"));
        assertTrue(validator.validate(valid).isEmpty());
    }
}
