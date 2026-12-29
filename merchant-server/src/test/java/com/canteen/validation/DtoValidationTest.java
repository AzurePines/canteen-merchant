package com.canteen.validation;

import com.canteen.controller.admin.DishController;
import com.canteen.controller.admin.EmployeeController;
import com.canteen.controller.admin.SetmealContorller;
import com.canteen.dto.DishDTO;
import com.canteen.dto.EmployeeDTO;
import com.canteen.dto.EmployeeLoginDTO;
import com.canteen.dto.OrdersSubmitDTO;
import com.canteen.dto.SetmealDTO;
import org.junit.jupiter.api.Test;

import javax.validation.ConstraintViolation;
import javax.validation.Valid;
import javax.validation.Validation;
import javax.validation.Validator;
import javax.validation.ValidatorFactory;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.util.Arrays;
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

    @Test
    void dishShouldRequireNameCategoryAndPrice() {
        Set<ConstraintViolation<DishDTO>> missing = validator.validate(new DishDTO());
        assertEquals(3, missing.size());
        assertTrue(missing.stream().anyMatch(v -> "菜品名称不能为空".equals(v.getMessage())));
        assertTrue(missing.stream().anyMatch(v -> "菜品分类不能为空".equals(v.getMessage())));
        assertTrue(missing.stream().anyMatch(v -> "菜品价格不能为空".equals(v.getMessage())));

        DishDTO zeroPrice = new DishDTO();
        zeroPrice.setName("宫保鸡丁");
        zeroPrice.setCategoryId(1L);
        zeroPrice.setPrice(BigDecimal.ZERO);
        Set<ConstraintViolation<DishDTO>> priceViolations = validator.validate(zeroPrice);
        assertEquals(1, priceViolations.size());
        assertEquals("菜品价格必须大于0", priceViolations.iterator().next().getMessage());

        DishDTO valid = new DishDTO();
        valid.setName("宫保鸡丁");
        valid.setCategoryId(1L);
        valid.setPrice(new BigDecimal("28.00"));
        assertTrue(validator.validate(valid).isEmpty());
    }

    @Test
    void setmealShouldRequireNameCategoryAndPrice() {
        Set<ConstraintViolation<SetmealDTO>> missing = validator.validate(new SetmealDTO());
        assertEquals(3, missing.size());
        assertTrue(missing.stream().anyMatch(v -> "套餐名称不能为空".equals(v.getMessage())));
        assertTrue(missing.stream().anyMatch(v -> "套餐分类不能为空".equals(v.getMessage())));
        assertTrue(missing.stream().anyMatch(v -> "套餐价格不能为空".equals(v.getMessage())));

        SetmealDTO zeroPrice = new SetmealDTO();
        zeroPrice.setName("双人餐");
        zeroPrice.setCategoryId(2L);
        zeroPrice.setPrice(new BigDecimal("-1"));
        Set<ConstraintViolation<SetmealDTO>> priceViolations = validator.validate(zeroPrice);
        assertEquals(1, priceViolations.size());
        assertEquals("套餐价格必须大于0", priceViolations.iterator().next().getMessage());

        SetmealDTO valid = new SetmealDTO();
        valid.setName("双人餐");
        valid.setCategoryId(2L);
        valid.setPrice(new BigDecimal("49.90"));
        assertTrue(validator.validate(valid).isEmpty());
    }

    @Test
    void employeeShouldRequireUsernameNameAndPhone() {
        Set<ConstraintViolation<EmployeeDTO>> missing = validator.validate(new EmployeeDTO());
        assertEquals(3, missing.size());
        assertTrue(missing.stream().anyMatch(v -> "用户名不能为空".equals(v.getMessage())));
        assertTrue(missing.stream().anyMatch(v -> "姓名不能为空".equals(v.getMessage())));
        assertTrue(missing.stream().anyMatch(v -> "手机号不能为空".equals(v.getMessage())));

        EmployeeDTO badPhone = new EmployeeDTO();
        badPhone.setUsername("zhangsan");
        badPhone.setName("张三");
        badPhone.setPhone("12345");
        Set<ConstraintViolation<EmployeeDTO>> phoneViolations = validator.validate(badPhone);
        assertEquals(1, phoneViolations.size());
        assertEquals("手机号格式不正确", phoneViolations.iterator().next().getMessage());

        EmployeeDTO valid = new EmployeeDTO();
        valid.setUsername("zhangsan");
        valid.setName("张三");
        valid.setPhone("13800000000");
        assertTrue(validator.validate(valid).isEmpty());
    }

    @Test
    void adminWriteEndpointsShouldEnableValid() throws Exception {
        assertValidOnRequestBody(DishController.class, "add", DishDTO.class);
        assertValidOnRequestBody(DishController.class, "update", DishDTO.class);
        assertValidOnRequestBody(SetmealContorller.class, "addSetmeal", SetmealDTO.class);
        assertValidOnRequestBody(SetmealContorller.class, "uodateSetmeal", SetmealDTO.class);
        assertValidOnRequestBody(EmployeeController.class, "save", EmployeeDTO.class);
        assertValidOnRequestBody(EmployeeController.class, "update", EmployeeDTO.class);
    }

    private void assertValidOnRequestBody(Class<?> controller, String methodName, Class<?> bodyType) throws Exception {
        Method method = Arrays.stream(controller.getDeclaredMethods())
                .filter(m -> m.getName().equals(methodName))
                .filter(m -> Arrays.asList(m.getParameterTypes()).contains(bodyType))
                .findFirst()
                .orElseThrow(() -> new AssertionError("未找到方法：" + controller.getSimpleName() + "#" + methodName));
        boolean annotated = Arrays.stream(method.getParameterAnnotations())
                .anyMatch(annotations -> Arrays.stream(annotations).anyMatch(a -> a instanceof Valid));
        assertTrue(annotated, controller.getSimpleName() + "#" + methodName + " 缺少 @Valid");
    }
}
