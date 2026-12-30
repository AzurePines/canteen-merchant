package com.canteen.aspect;

import com.canteen.annotation.OperationLog;
import com.canteen.controller.admin.DishController;
import com.canteen.controller.admin.EmployeeController;
import com.canteen.controller.admin.OrderController;
import com.canteen.controller.admin.SetmealContorller;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class AdminOperationLogAnnotationTest {

    @Test
    void employeeWriteEndpointsShouldHaveOperationLog() throws Exception {
        assertAnnotated(EmployeeController.class, "save", "新增员工");
        assertAnnotated(EmployeeController.class, "startOrStop", "启用或禁用员工账号");
        assertAnnotated(EmployeeController.class, "update", "编辑员工信息");
        assertAnnotated(EmployeeController.class, "editPassword", "修改员工密码");
    }

    @Test
    void dishWriteEndpointsShouldHaveOperationLog() throws Exception {
        assertAnnotated(DishController.class, "add", "新增菜品");
        assertAnnotated(DishController.class, "delete", "批量删除菜品");
        assertAnnotated(DishController.class, "update", "修改菜品");
        assertAnnotated(DishController.class, "updateStatus", "菜品起售停售");
    }

    @Test
    void setmealWriteEndpointsShouldHaveOperationLog() throws Exception {
        assertAnnotated(SetmealContorller.class, "addSetmeal", "新增套餐");
        assertAnnotated(SetmealContorller.class, "uodateSetmeal", "修改套餐");
        assertAnnotated(SetmealContorller.class, "updateStatus", "套餐起售停售");
        assertAnnotated(SetmealContorller.class, "delete", "批量删除套餐");
    }

    @Test
    void orderWriteEndpointsShouldHaveOperationLog() throws Exception {
        assertAnnotated(OrderController.class, "confirm", "接单");
        assertAnnotated(OrderController.class, "delivery", "派送订单");
        assertAnnotated(OrderController.class, "complete", "完成订单");
        assertAnnotated(OrderController.class, "rejection", "拒单");
        assertAnnotated(OrderController.class, "cancel", "取消订单");
    }

    private void assertAnnotated(Class<?> clazz, String methodName, String expected) throws Exception {
        Method method = Arrays.stream(clazz.getDeclaredMethods())
                .filter(item -> item.getName().equals(methodName))
                .findFirst()
                .orElseThrow(() -> new NoSuchMethodException(clazz.getSimpleName() + "#" + methodName));
        OperationLog annotation = method.getAnnotation(OperationLog.class);
        assertNotNull(annotation, clazz.getSimpleName() + "#" + methodName + " 缺少 @OperationLog");
        assertEquals(expected, annotation.value());
    }
}
