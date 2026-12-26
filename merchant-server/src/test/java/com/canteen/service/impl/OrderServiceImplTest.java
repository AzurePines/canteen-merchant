package com.canteen.service.impl;

import com.canteen.dto.OrdersPageQueryDTO;
import com.canteen.entity.OrderDetail;
import com.canteen.entity.Orders;
import com.canteen.mapper.OrderDetailMapper;
import com.canteen.mapper.OrderMapper;
import com.canteen.result.PageResult;
import com.canteen.vo.OrderStatisticsVO;
import com.canteen.vo.OrderVO;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceImplTest {

    @Mock
    private OrderMapper orderMapper;
    @Mock
    private OrderDetailMapper orderDetailMapper;

    @InjectMocks
    private OrderServiceImpl orderService;

    @AfterEach
    void tearDown() {
        PageHelper.clearPage();
    }

    @Test
    void conditionSearch_shouldFillOrderDishesAndDetails() {
        OrdersPageQueryDTO dto = new OrdersPageQueryDTO();
        dto.setPage(1);
        dto.setPageSize(10);
        dto.setStatus(Orders.TO_BE_CONFIRMED);

        Orders order = new Orders();
        order.setId(100L);
        order.setNumber("202612260001");
        order.setAmount(new BigDecimal("36.00"));
        Page<Orders> page = new Page<>(1, 10);
        page.setTotal(1);
        page.add(order);

        OrderDetail dish = new OrderDetail();
        dish.setName("宫保鸡丁");
        dish.setNumber(2);
        OrderDetail rice = new OrderDetail();
        rice.setName("米饭");
        rice.setNumber(1);
        when(orderMapper.pageQuery(any(OrdersPageQueryDTO.class))).thenReturn(page);
        when(orderDetailMapper.getById(100L)).thenReturn(Arrays.asList(dish, rice));

        PageResult result = orderService.conditionSearch(dto);

        assertEquals(1, result.getTotal());
        List records = result.getRecords();
        assertEquals(1, records.size());
        OrderVO orderVO = (OrderVO) records.get(0);
        assertEquals("202612260001", orderVO.getNumber());
        assertEquals("宫保鸡丁*2;米饭*1;", orderVO.getOrderDishes());
        assertEquals(2, orderVO.getOrderDetailList().size());
    }

    @Test
    void conditionSearch_shouldReturnEmptyPageWhenNoData() {
        OrdersPageQueryDTO dto = new OrdersPageQueryDTO();
        dto.setPage(1);
        dto.setPageSize(10);
        Page<Orders> page = new Page<>(1, 10);
        page.setTotal(0);
        when(orderMapper.pageQuery(any(OrdersPageQueryDTO.class))).thenReturn(page);

        PageResult result = orderService.conditionSearch(dto);

        assertEquals(0, result.getTotal());
        assertEquals(0, result.getRecords().size());
    }

    @Test
    void statistics_shouldCountEveryOrderStatus() {
        when(orderMapper.countByMap(anyMap())).thenReturn(3, 2, 5);

        OrderStatisticsVO result = orderService.statistics();

        assertEquals(3, result.getToBeConfirmed());
        assertEquals(2, result.getConfirmed());
        assertEquals(5, result.getDeliveryInProgress());
        verify(orderMapper, times(3)).countByMap(anyMap());
    }
}
