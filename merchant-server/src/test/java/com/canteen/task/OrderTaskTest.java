package com.canteen.task;

import com.canteen.entity.Orders;
import com.canteen.mapper.OrderMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderTaskTest {

    @Mock
    private OrderMapper orderMapper;

    @InjectMocks
    private OrderTask orderTask;

    @Test
    void processTimeoutOrder_shouldCancelPendingOrders() {
        Orders first = new Orders();
        first.setId(1L);
        Orders second = new Orders();
        second.setId(2L);
        when(orderMapper.getByStatusAndOrderTimeLT(eq(Orders.PENDING_PAYMENT), any(LocalDateTime.class)))
                .thenReturn(Arrays.asList(first, second));

        orderTask.processTimeoutOrder();

        ArgumentCaptor<Orders> captor = ArgumentCaptor.forClass(Orders.class);
        verify(orderMapper, times(2)).update(captor.capture());
        List<Orders> updated = captor.getAllValues();
        assertEquals(Orders.CANCELLED, updated.get(0).getStatus());
        assertEquals("订单超时，已取消", updated.get(0).getCancelReason());
        assertNotNull(updated.get(0).getCancelTime());
        assertEquals(2L, updated.get(1).getId());
    }

    @Test
    void processDelayOrder_shouldCompleteDeliveryOrders() {
        Orders order = new Orders();
        order.setId(3L);
        when(orderMapper.getByStatusAndOrderTimeLT(eq(Orders.DELIVERY_IN_PROGRESS), any(LocalDateTime.class)))
                .thenReturn(Collections.singletonList(order));

        orderTask.processDelayOrder();

        verify(orderMapper).update(order);
        assertEquals(Orders.COMPLETED, order.getStatus());
        assertNotNull(order.getDeliveryTime());
    }

    @Test
    void processTimeoutOrder_shouldDoNothingWhenNoOrders() {
        when(orderMapper.getByStatusAndOrderTimeLT(eq(Orders.PENDING_PAYMENT), any(LocalDateTime.class)))
                .thenReturn(Collections.emptyList());

        orderTask.processTimeoutOrder();

        verify(orderMapper, never()).update(any());
    }

    @Test
    void processDelayOrder_shouldHandleNullResult() {
        when(orderMapper.getByStatusAndOrderTimeLT(eq(Orders.DELIVERY_IN_PROGRESS), any(LocalDateTime.class)))
                .thenReturn(null);

        orderTask.processDelayOrder();

        verify(orderMapper, never()).update(any());
    }
}
