package com.canteen.service.impl;

import com.canteen.dto.CategoryPageQueryDTO;
import com.canteen.dto.DishPageQueryDTO;
import com.canteen.dto.EmployeePageQueryDTO;
import com.canteen.dto.OrdersPageQueryDTO;
import com.canteen.dto.SetmealPageQueryDTO;
import com.canteen.entity.Category;
import com.canteen.entity.Employee;
import com.canteen.entity.Orders;
import com.canteen.mapper.CategoryMapper;
import com.canteen.mapper.DishMapper;
import com.canteen.mapper.EmployeeMapper;
import com.canteen.mapper.OrderDetailMapper;
import com.canteen.mapper.OrderMapper;
import com.canteen.mapper.SetmealMapper;
import com.canteen.utils.PageParamUtil;
import com.canteen.vo.DishVO;
import com.canteen.vo.SetmealVO;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * 分页查询接口对 page/pageSize 的兜底修正
 */
@ExtendWith(MockitoExtension.class)
class PageParamGuardTest {

    @Mock
    private CategoryMapper categoryMapper;
    @Mock
    private DishMapper dishMapper;
    @Mock
    private EmployeeMapper employeeMapper;
    @Mock
    private SetmealMapper setmealMapper;
    @Mock
    private OrderMapper orderMapper;
    @Mock
    private OrderDetailMapper orderDetailMapper;

    @InjectMocks
    private CategoryServiceImpl categoryService;
    @InjectMocks
    private DishServiceImpl dishService;
    @InjectMocks
    private EmployeeServiceImpl employeeService;
    @InjectMocks
    private SetmealServiceImpl setmealService;
    @InjectMocks
    private OrderServiceImpl orderService;

    @AfterEach
    void tearDown() {
        PageHelper.clearPage();
    }

    private void assertLocalPage(int expectedPageNum, int expectedPageSize) {
        Page<?> localPage = PageHelper.getLocalPage();
        assertEquals(expectedPageNum, localPage.getPageNum());
        assertEquals(expectedPageSize, localPage.getPageSize());
    }

    @Test
    void categoryPageQuery_shouldFixIllegalParams() {
        when(categoryMapper.pageQuery(any())).thenReturn(new Page<Category>());
        CategoryPageQueryDTO dto = new CategoryPageQueryDTO();
        dto.setPage(0);
        dto.setPageSize(-1);

        categoryService.pageQuery(dto);

        assertLocalPage(1, 10);
    }

    @Test
    void dishPageQuery_shouldCapPageSizeAt100() {
        when(dishMapper.pageQuery(any())).thenReturn(new Page<DishVO>());
        DishPageQueryDTO dto = new DishPageQueryDTO();
        dto.setPage(2);
        dto.setPageSize(500);

        dishService.pageQuery(dto);

        assertLocalPage(2, 100);
    }

    @Test
    void employeePageQuery_shouldFixZeroParams() {
        when(employeeMapper.pageQuery(any())).thenReturn(new Page<Employee>());
        EmployeePageQueryDTO dto = new EmployeePageQueryDTO();
        dto.setPage(0);
        dto.setPageSize(0);

        employeeService.pageQuery(dto);

        assertLocalPage(1, 10);
    }

    @Test
    void setmealPageQuery_shouldFixNegativePageAndCapPageSize() {
        when(setmealMapper.pageQuery(any())).thenReturn(new Page<SetmealVO>());
        SetmealPageQueryDTO dto = new SetmealPageQueryDTO();
        dto.setPage(-2);
        dto.setPageSize(999);

        setmealService.pageQuery(dto);

        assertLocalPage(1, 100);
    }

    @Test
    void conditionSearch_shouldFixIllegalParams() {
        when(orderMapper.pageQuery(any())).thenReturn(new Page<Orders>());
        OrdersPageQueryDTO dto = new OrdersPageQueryDTO();
        dto.setPage(0);
        dto.setPageSize(0);

        orderService.conditionSearch(dto);

        assertLocalPage(1, 10);
    }

    @Test
    void pageQueryUser_shouldCapPageSizeAt100() {
        when(orderMapper.pageQuery(any())).thenReturn(new Page<Orders>());

        orderService.pageQueryUser(0, 500, null);

        assertLocalPage(PageParamUtil.DEFAULT_PAGE, PageParamUtil.MAX_PAGE_SIZE);
    }
}
