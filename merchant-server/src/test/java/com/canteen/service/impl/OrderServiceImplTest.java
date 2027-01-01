package com.canteen.service.impl;

import com.canteen.constant.MessageConstant;
import com.canteen.context.BaseContext;
import com.canteen.dto.OrdersCancelDTO;
import com.canteen.dto.OrdersConfirmDTO;
import com.canteen.dto.OrdersPageQueryDTO;
import com.canteen.dto.OrdersRejectionDTO;
import com.canteen.dto.OrdersSubmitDTO;
import com.canteen.entity.AddressBook;
import com.canteen.entity.OrderDetail;
import com.canteen.entity.Orders;
import com.canteen.entity.ShoppingCart;
import com.canteen.exception.OrderBusinessException;
import com.canteen.mapper.AddressBookMapper;
import com.canteen.mapper.OrderDetailMapper;
import com.canteen.mapper.OrderMapper;
import com.canteen.mapper.ShoppingCartMapper;
import com.canteen.result.PageResult;
import com.canteen.utils.WeChatPayUtil;
import com.canteen.vo.OrderStatisticsVO;
import com.canteen.vo.OrderVO;
import com.canteen.websocket.WebSocketServer;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceImplTest {

    @Mock
    private OrderMapper orderMapper;
    @Mock
    private OrderDetailMapper orderDetailMapper;
    @Mock
    private AddressBookMapper addressBookMapper;
    @Mock
    private ShoppingCartMapper shoppingCartMapper;
    @Mock
    private WebSocketServer webSocketServer;
    @Mock
    private WeChatPayUtil weChatPayUtil;
    @Mock
    private RedisTemplate redisTemplate;
    @Mock
    private ValueOperations valueOperations;
    @Mock
    private Executor orderPushExecutor;

    @InjectMocks
    private OrderServiceImpl orderService;

    @AfterEach
    void tearDown() {
        PageHelper.clearPage();
        BaseContext.removeCurrentId();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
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
    void pageQueryUser_shouldFillOrderDishesAndDetails() {
        BaseContext.setCurrentId(6L);
        Orders order = new Orders();
        order.setId(200L);
        order.setNumber("202612260200");
        order.setStatus(Orders.COMPLETED);
        Page<Orders> page = new Page<>(1, 10);
        page.setTotal(1);
        page.add(order);

        OrderDetail dish = new OrderDetail();
        dish.setName("鱼香肉丝");
        dish.setNumber(1);
        OrderDetail soup = new OrderDetail();
        soup.setName("紫菜蛋花汤");
        soup.setNumber(2);
        when(orderMapper.pageQuery(any(OrdersPageQueryDTO.class))).thenReturn(page);
        when(orderDetailMapper.getById(200L)).thenReturn(Arrays.asList(dish, soup));

        PageResult result = orderService.pageQueryUser(1, 10, Orders.COMPLETED);

        assertEquals(1, result.getTotal());
        List records = result.getRecords();
        assertEquals(1, records.size());
        OrderVO orderVO = (OrderVO) records.get(0);
        assertEquals("202612260200", orderVO.getNumber());
        assertEquals("鱼香肉丝*1;紫菜蛋花汤*2;", orderVO.getOrderDishes());
        assertEquals(2, orderVO.getOrderDetailList().size());
    }

    @Test
    void pageQueryUser_shouldSetEmptyOrderDishesWhenNoDetails() {
        BaseContext.setCurrentId(6L);
        Orders order = new Orders();
        order.setId(201L);
        Page<Orders> page = new Page<>(1, 10);
        page.setTotal(1);
        page.add(order);
        when(orderMapper.pageQuery(any(OrdersPageQueryDTO.class))).thenReturn(page);
        when(orderDetailMapper.getById(201L)).thenReturn(Collections.emptyList());

        PageResult result = orderService.pageQueryUser(1, 10, null);

        OrderVO orderVO = (OrderVO) result.getRecords().get(0);
        assertEquals("", orderVO.getOrderDishes());
        assertTrue(orderVO.getOrderDetailList().isEmpty());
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

    @Test
    void submit_shouldRecalculateAmountFromShoppingCart() {
        BaseContext.setCurrentId(5L);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.setIfAbsent("order:submit:5", "1", 5L, TimeUnit.SECONDS)).thenReturn(true);
        AddressBook addressBook = new AddressBook();
        addressBook.setPhone("13800000000");
        addressBook.setConsignee("测试用户");
        when(addressBookMapper.getById(1L)).thenReturn(addressBook);

        ShoppingCart first = new ShoppingCart();
        first.setAmount(new BigDecimal("12.50"));
        first.setNumber(2);
        ShoppingCart second = new ShoppingCart();
        second.setAmount(new BigDecimal("4.00"));
        second.setNumber(3);
        when(shoppingCartMapper.list(any(ShoppingCart.class))).thenReturn(Arrays.asList(first, second));

        OrdersSubmitDTO dto = new OrdersSubmitDTO();
        dto.setAddressBookId(1L);
        dto.setPayMethod(1);
        dto.setPackAmount(2);
        // 前端故意传一个错误金额，提交时应被服务端计算结果覆盖
        dto.setAmount(new BigDecimal("0.01"));

        orderService.submit(dto);

        ArgumentCaptor<Orders> captor = ArgumentCaptor.forClass(Orders.class);
        verify(orderMapper).insert(captor.capture());
        Orders saved = captor.getValue();
        // 12.50 * 2 + 4.00 * 3 + 打包费 2 = 39.00
        assertEquals(0, new BigDecimal("39.00").compareTo(saved.getAmount()));
        assertEquals(5L, saved.getUserId());
        verify(orderDetailMapper).insertBatch(any());
        verify(shoppingCartMapper).deleteByUserId(5L);
    }

    @Test
    void submit_shouldRejectRepeatSubmissionWithinFiveSeconds() {
        BaseContext.setCurrentId(5L);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.setIfAbsent("order:submit:5", "1", 5L, TimeUnit.SECONDS)).thenReturn(false);

        OrdersSubmitDTO dto = new OrdersSubmitDTO();
        dto.setAddressBookId(1L);

        OrderBusinessException ex = assertThrows(OrderBusinessException.class,
                () -> orderService.submit(dto));

        assertEquals("请勿重复提交订单", ex.getMessage());
        verify(addressBookMapper, never()).getById(any());
        verify(orderMapper, never()).insert(any());
    }

    @Test
    void generateOrderNumber_shouldNotCollideWithinSameMillisecond() {
        Set<String> numbers = new HashSet<>();
        for (int i = 0; i < 2000; i++) {
            String number = OrderServiceImpl.generateOrderNumber(5L);
            assertTrue(number.matches("\\d{21}5"), number);
            numbers.add(number);
        }
        assertEquals(2000, numbers.size());
    }

    @Test
    void generateOrderNumber_shouldFallbackWhenUserIdIsNull() {
        String number = OrderServiceImpl.generateOrderNumber(null);

        assertTrue(number.matches("\\d{21}0"), number);
    }

    @Test
    void submit_shouldUseGeneratedOrderNumber() {
        BaseContext.setCurrentId(5L);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.setIfAbsent("order:submit:5", "1", 5L, TimeUnit.SECONDS)).thenReturn(true);
        AddressBook addressBook = new AddressBook();
        addressBook.setPhone("13800000000");
        addressBook.setConsignee("测试用户");
        when(addressBookMapper.getById(1L)).thenReturn(addressBook);
        ShoppingCart cart = new ShoppingCart();
        cart.setAmount(new BigDecimal("10.00"));
        cart.setNumber(1);
        when(shoppingCartMapper.list(any(ShoppingCart.class))).thenReturn(Collections.singletonList(cart));
        OrdersSubmitDTO dto = new OrdersSubmitDTO();
        dto.setAddressBookId(1L);

        orderService.submit(dto);

        ArgumentCaptor<Orders> captor = ArgumentCaptor.forClass(Orders.class);
        verify(orderMapper).insert(captor.capture());
        String number = captor.getValue().getNumber();
        assertTrue(number.matches("\\d{21}5"), number);
    }

    @Test
    void submit_shouldInitializePayStatusAsUnPaid() {
        BaseContext.setCurrentId(7L);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.setIfAbsent("order:submit:7", "1", 5L, TimeUnit.SECONDS)).thenReturn(true);
        AddressBook addressBook = new AddressBook();
        addressBook.setPhone("13900000000");
        addressBook.setConsignee("测试用户");
        when(addressBookMapper.getById(2L)).thenReturn(addressBook);
        ShoppingCart cart = new ShoppingCart();
        cart.setAmount(new BigDecimal("8.00"));
        cart.setNumber(1);
        when(shoppingCartMapper.list(any(ShoppingCart.class))).thenReturn(Collections.singletonList(cart));
        OrdersSubmitDTO dto = new OrdersSubmitDTO();
        dto.setAddressBookId(2L);

        orderService.submit(dto);

        ArgumentCaptor<Orders> captor = ArgumentCaptor.forClass(Orders.class);
        verify(orderMapper).insert(captor.capture());
        Orders saved = captor.getValue();
        assertEquals(Orders.PENDING_PAYMENT, saved.getStatus());
        // 修复前此处误写为 PENDING_PAYMENT(1=已支付)
        assertEquals(Orders.UN_PAID, saved.getPayStatus());
    }

    @Test
    void paySuccess_shouldUpdateOrderAndPushMessageForFirstCallback() {
        Orders order = new Orders();
        order.setId(7L);
        order.setStatus(Orders.PENDING_PAYMENT);
        order.setPayStatus(Orders.UN_PAID);
        when(orderMapper.getByNumber("N1")).thenReturn(order);
        when(orderMapper.updatePaidByNumber(eq("N1"), eq(Orders.TO_BE_CONFIRMED), eq(Orders.PAID), any(LocalDateTime.class)))
                .thenReturn(1);
        doAnswer(invocation -> {
            ((Runnable) invocation.getArgument(0)).run();
            return null;
        }).when(orderPushExecutor).execute(any(Runnable.class));

        orderService.paySuccess("N1");

        verify(orderMapper).updatePaidByNumber(eq("N1"), eq(Orders.TO_BE_CONFIRMED), eq(Orders.PAID), any(LocalDateTime.class));
        ArgumentCaptor<String> messageCaptor = ArgumentCaptor.forClass(String.class);
        verify(webSocketServer).sendToAllClient(messageCaptor.capture());
        String json = messageCaptor.getValue();
        assertTrue(json.contains("\"type\":1"));
        assertTrue(json.contains("\"orderId\":7"));
        assertTrue(json.contains("N1"));
    }

    @Test
    void paySuccess_shouldIgnoreRepeatedCallbackWhenAlreadyPaid() {
        Orders order = new Orders();
        order.setId(7L);
        order.setStatus(Orders.TO_BE_CONFIRMED);
        order.setPayStatus(Orders.PAID);
        when(orderMapper.getByNumber("N1")).thenReturn(order);

        orderService.paySuccess("N1");

        verify(orderMapper, never()).updatePaidByNumber(any(), any(), any(), any());
        verify(webSocketServer, never()).sendToAllClient(anyString());
    }

    @Test
    void paySuccess_shouldDoNothingWhenOrderNotFound() {
        when(orderMapper.getByNumber("N404")).thenReturn(null);

        orderService.paySuccess("N404");

        verify(orderMapper, never()).updatePaidByNumber(any(), any(), any(), any());
        verify(webSocketServer, never()).sendToAllClient(anyString());
    }

    @Test
    void paySuccess_shouldNotPushWhenConditionalUpdateAffectedZeroRows() {
        Orders order = new Orders();
        order.setId(8L);
        order.setStatus(Orders.PENDING_PAYMENT);
        order.setPayStatus(Orders.UN_PAID);
        when(orderMapper.getByNumber("N2")).thenReturn(order);
        when(orderMapper.updatePaidByNumber(eq("N2"), any(), any(), any(LocalDateTime.class))).thenReturn(0);

        orderService.paySuccess("N2");

        verify(orderPushExecutor, never()).execute(any(Runnable.class));
        verify(webSocketServer, never()).sendToAllClient(anyString());
    }

    @Test
    void paySuccess_shouldPushAsynchronouslyAfterTransactionCommit() {
        Orders order = new Orders();
        order.setId(9L);
        order.setStatus(Orders.PENDING_PAYMENT);
        order.setPayStatus(Orders.UN_PAID);
        when(orderMapper.getByNumber("N3")).thenReturn(order);
        when(orderMapper.updatePaidByNumber(eq("N3"), any(), any(), any(LocalDateTime.class))).thenReturn(1);
        TransactionSynchronizationManager.initSynchronization();
        try {
            orderService.paySuccess("N3");

            // 事务尚未提交时不推送
            verify(orderPushExecutor, never()).execute(any(Runnable.class));
            verify(webSocketServer, never()).sendToAllClient(anyString());

            List<TransactionSynchronization> synchronizations = TransactionSynchronizationManager.getSynchronizations();
            assertEquals(1, synchronizations.size());
            synchronizations.forEach(TransactionSynchronization::afterCommit);

            ArgumentCaptor<Runnable> taskCaptor = ArgumentCaptor.forClass(Runnable.class);
            verify(orderPushExecutor).execute(taskCaptor.capture());
            verify(webSocketServer, never()).sendToAllClient(anyString());

            taskCaptor.getValue().run();

            ArgumentCaptor<String> messageCaptor = ArgumentCaptor.forClass(String.class);
            verify(webSocketServer).sendToAllClient(messageCaptor.capture());
            String json = messageCaptor.getValue();
            assertTrue(json.contains("\"type\":1"));
            assertTrue(json.contains("\"orderId\":9"));
            assertTrue(json.contains("N3"));
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void paySuccess_shouldSwallowPushFailureAfterCommit() {
        Orders order = new Orders();
        order.setId(10L);
        order.setStatus(Orders.PENDING_PAYMENT);
        order.setPayStatus(Orders.UN_PAID);
        when(orderMapper.getByNumber("N4")).thenReturn(order);
        when(orderMapper.updatePaidByNumber(eq("N4"), any(), any(), any(LocalDateTime.class))).thenReturn(1);
        doAnswer(invocation -> {
            ((Runnable) invocation.getArgument(0)).run();
            return null;
        }).when(orderPushExecutor).execute(any(Runnable.class));
        org.mockito.Mockito.doThrow(new RuntimeException("连接已断开"))
                .when(webSocketServer).sendToAllClient(anyString());

        org.junit.jupiter.api.Assertions.assertDoesNotThrow(() -> orderService.paySuccess("N4"));

        verify(webSocketServer).sendToAllClient(anyString());
    }

    @Test
    void confirm_shouldChangeStatusToConfirmed() {
        Orders db = new Orders();
        db.setId(10L);
        db.setStatus(Orders.TO_BE_CONFIRMED);
        when(orderMapper.getById(10L)).thenReturn(db);
        when(orderMapper.updateStatusByIdAndStatus(eq(10L), eq(Orders.TO_BE_CONFIRMED), eq(Orders.CONFIRMED), any())).thenReturn(1);
        OrdersConfirmDTO dto = new OrdersConfirmDTO();
        dto.setId(10L);

        orderService.confirm(dto);

        verify(orderMapper).updateStatusByIdAndStatus(eq(10L), eq(Orders.TO_BE_CONFIRMED), eq(Orders.CONFIRMED), any());
    }

    @Test
    void confirm_shouldRejectWhenStatusIsNotToBeConfirmed() {
        Orders db = new Orders();
        db.setId(10L);
        db.setStatus(Orders.PENDING_PAYMENT);
        when(orderMapper.getById(10L)).thenReturn(db);
        OrdersConfirmDTO dto = new OrdersConfirmDTO();
        dto.setId(10L);

        OrderBusinessException ex = assertThrows(OrderBusinessException.class, () -> orderService.confirm(dto));

        assertEquals(MessageConstant.ORDER_STATUS_ERROR, ex.getMessage());
        verify(orderMapper, never()).updateStatusByIdAndStatus(any(), any(), any(), any());
    }

    @Test
    void confirm_shouldThrowWhenConditionalUpdateAffectedZeroRows() {
        Orders db = new Orders();
        db.setId(13L);
        db.setStatus(Orders.TO_BE_CONFIRMED);
        when(orderMapper.getById(13L)).thenReturn(db);
        when(orderMapper.updateStatusByIdAndStatus(eq(13L), eq(Orders.TO_BE_CONFIRMED), eq(Orders.CONFIRMED), any())).thenReturn(0);
        OrdersConfirmDTO dto = new OrdersConfirmDTO();
        dto.setId(13L);

        OrderBusinessException ex = assertThrows(OrderBusinessException.class, () -> orderService.confirm(dto));

        assertEquals(MessageConstant.ORDER_STATUS_ERROR, ex.getMessage());
    }

    @Test
    void delivery_shouldRejectWhenOrderNotFound() {
        when(orderMapper.getById(11L)).thenReturn(null);

        OrderBusinessException ex = assertThrows(OrderBusinessException.class, () -> orderService.delivery(11L));

        assertEquals(MessageConstant.ORDER_NOT_FOUND, ex.getMessage());
        verify(orderMapper, never()).updateStatusByIdAndStatus(any(), any(), any(), any());
    }

    @Test
    void deliveryAndComplete_shouldMoveStatusForward() {
        Orders confirmed = new Orders();
        confirmed.setId(12L);
        confirmed.setStatus(Orders.CONFIRMED);
        when(orderMapper.getById(12L)).thenReturn(confirmed);
        when(orderMapper.updateStatusByIdAndStatus(eq(12L), eq(Orders.CONFIRMED), eq(Orders.DELIVERY_IN_PROGRESS), any())).thenReturn(1);

        orderService.delivery(12L);

        Orders delivering = new Orders();
        delivering.setId(12L);
        delivering.setStatus(Orders.DELIVERY_IN_PROGRESS);
        when(orderMapper.getById(12L)).thenReturn(delivering);
        when(orderMapper.updateStatusByIdAndStatus(eq(12L), eq(Orders.DELIVERY_IN_PROGRESS), eq(Orders.COMPLETED), any())).thenReturn(1);

        orderService.complete(12L);

        verify(orderMapper).updateStatusByIdAndStatus(eq(12L), eq(Orders.CONFIRMED), eq(Orders.DELIVERY_IN_PROGRESS), any());
        ArgumentCaptor<LocalDateTime> timeCaptor = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(orderMapper).updateStatusByIdAndStatus(eq(12L), eq(Orders.DELIVERY_IN_PROGRESS), eq(Orders.COMPLETED), timeCaptor.capture());
        assertNotNull(timeCaptor.getValue());
    }

    @Test
    void getById_shouldReturnOrderWhenOwnerMatches() {
        BaseContext.setCurrentId(1L);
        Orders order = new Orders();
        order.setId(20L);
        order.setUserId(1L);
        order.setNumber("202612260020");
        OrderDetail detail = new OrderDetail();
        detail.setName("米饭");
        detail.setNumber(1);
        when(orderMapper.getById(20L)).thenReturn(order);
        when(orderDetailMapper.getById(20L)).thenReturn(Collections.singletonList(detail));

        OrderVO result = orderService.getById(20L);

        assertEquals("202612260020", result.getNumber());
        assertEquals(1, result.getOrderDetailList().size());
    }

    @Test
    void getById_shouldRejectWhenOrderBelongsToOther() {
        BaseContext.setCurrentId(1L);
        Orders order = new Orders();
        order.setId(21L);
        order.setUserId(2L);
        when(orderMapper.getById(21L)).thenReturn(order);

        OrderBusinessException ex = assertThrows(OrderBusinessException.class, () -> orderService.getById(21L));

        assertEquals(MessageConstant.ORDER_ACCESS_DENIED, ex.getMessage());
        verify(orderDetailMapper, never()).getById(any());
    }

    @Test
    void cancel_shouldAllowOwnerToCancel() throws Exception {
        BaseContext.setCurrentId(1L);
        Orders order = new Orders();
        order.setId(22L);
        order.setUserId(1L);
        order.setStatus(Orders.PENDING_PAYMENT);
        when(orderMapper.getById(22L)).thenReturn(order);

        orderService.cancel(22L);

        ArgumentCaptor<Orders> captor = ArgumentCaptor.forClass(Orders.class);
        verify(orderMapper).update(captor.capture());
        assertEquals(Orders.CANCELLED, captor.getValue().getStatus());
    }

    @Test
    void cancel_shouldRejectWhenOrderBelongsToOther() {
        BaseContext.setCurrentId(1L);
        Orders order = new Orders();
        order.setId(23L);
        order.setUserId(2L);
        order.setStatus(Orders.PENDING_PAYMENT);
        when(orderMapper.getById(23L)).thenReturn(order);

        OrderBusinessException ex = assertThrows(OrderBusinessException.class, () -> orderService.cancel(23L));

        assertEquals(MessageConstant.ORDER_ACCESS_DENIED, ex.getMessage());
        verify(orderMapper, never()).update(any());
    }

    @Test
    void cancel_shouldAllowToBeConfirmedOrderAndRefund() throws Exception {
        BaseContext.setCurrentId(1L);
        Orders order = new Orders();
        order.setId(24L);
        order.setNumber("N24");
        order.setUserId(1L);
        order.setStatus(Orders.TO_BE_CONFIRMED);
        when(orderMapper.getById(24L)).thenReturn(order);

        orderService.cancel(24L);

        verify(weChatPayUtil).refund(eq("N24"), eq("N24"), any(BigDecimal.class), any(BigDecimal.class));
        ArgumentCaptor<Orders> captor = ArgumentCaptor.forClass(Orders.class);
        verify(orderMapper).update(captor.capture());
        assertEquals(Orders.CANCELLED, captor.getValue().getStatus());
        assertEquals(Orders.REFUND, captor.getValue().getPayStatus());
    }

    @Test
    void cancel_shouldRejectCompletedOrder() throws Exception {
        BaseContext.setCurrentId(1L);
        Orders order = new Orders();
        order.setId(25L);
        order.setUserId(1L);
        order.setStatus(Orders.COMPLETED);
        when(orderMapper.getById(25L)).thenReturn(order);

        OrderBusinessException ex = assertThrows(OrderBusinessException.class, () -> orderService.cancel(25L));

        assertEquals(MessageConstant.ORDER_STATUS_ERROR, ex.getMessage());
        verify(orderMapper, never()).update(any());
        verify(weChatPayUtil, never()).refund(anyString(), anyString(), any(), any());
    }

    @Test
    void cancel_shouldRejectNullStatusWithoutUnboxing() {
        BaseContext.setCurrentId(1L);
        Orders order = new Orders();
        order.setId(26L);
        order.setUserId(1L);
        order.setStatus(null);
        when(orderMapper.getById(26L)).thenReturn(order);

        OrderBusinessException ex = assertThrows(OrderBusinessException.class, () -> orderService.cancel(26L));

        assertEquals(MessageConstant.ORDER_STATUS_ERROR, ex.getMessage());
        verify(orderMapper, never()).update(any());
    }

    @Test
    void rejection_shouldCancelUnpaidOrderAndWriteReason() throws Exception {
        Orders order = new Orders();
        order.setId(30L);
        order.setNumber("N30");
        order.setStatus(Orders.TO_BE_CONFIRMED);
        order.setPayStatus(Orders.UN_PAID);
        when(orderMapper.getById(30L)).thenReturn(order);
        when(orderMapper.updateStatusByIdAndStatus(30L, Orders.TO_BE_CONFIRMED, Orders.CANCELLED, null)).thenReturn(1);
        OrdersRejectionDTO dto = new OrdersRejectionDTO();
        dto.setId(30L);
        dto.setRejectionReason("菜品已售罄");

        orderService.rejection(dto);

        verify(orderMapper).updateStatusByIdAndStatus(30L, Orders.TO_BE_CONFIRMED, Orders.CANCELLED, null);
        ArgumentCaptor<Orders> captor = ArgumentCaptor.forClass(Orders.class);
        verify(orderMapper).update(captor.capture());
        Orders updated = captor.getValue();
        assertEquals(30L, updated.getId());
        assertEquals("菜品已售罄", updated.getRejectionReason());
        assertNotNull(updated.getCancelTime());
        assertEquals(null, updated.getPayStatus());
        verify(weChatPayUtil, never()).refund(anyString(), anyString(), any(), any());
    }

    @Test
    void rejection_shouldRefundWhenOrderPaid() throws Exception {
        Orders order = new Orders();
        order.setId(31L);
        order.setNumber("N31");
        order.setStatus(Orders.TO_BE_CONFIRMED);
        order.setPayStatus(Orders.PAID);
        when(orderMapper.getById(31L)).thenReturn(order);
        when(orderMapper.updateStatusByIdAndStatus(31L, Orders.TO_BE_CONFIRMED, Orders.CANCELLED, null)).thenReturn(1);
        OrdersRejectionDTO dto = new OrdersRejectionDTO();
        dto.setId(31L);
        dto.setRejectionReason("餐厅太忙");

        orderService.rejection(dto);

        verify(weChatPayUtil).refund(eq("N31"), eq("N31"), any(BigDecimal.class), any(BigDecimal.class));
        ArgumentCaptor<Orders> captor = ArgumentCaptor.forClass(Orders.class);
        verify(orderMapper).update(captor.capture());
        assertEquals(Orders.REFUND, captor.getValue().getPayStatus());
        assertEquals("餐厅太忙", captor.getValue().getRejectionReason());
    }

    @Test
    void rejection_shouldThrowWhenOrderNotFound() {
        when(orderMapper.getById(32L)).thenReturn(null);
        OrdersRejectionDTO dto = new OrdersRejectionDTO();
        dto.setId(32L);

        OrderBusinessException ex = assertThrows(OrderBusinessException.class, () -> orderService.rejection(dto));

        assertEquals(MessageConstant.ORDER_NOT_FOUND, ex.getMessage());
        verify(orderMapper, never()).updateStatusByIdAndStatus(any(), any(), any(), any());
    }

    @Test
    void rejection_shouldRejectWhenStatusIsNotToBeConfirmed() throws Exception {
        Orders order = new Orders();
        order.setId(33L);
        order.setStatus(Orders.CONFIRMED);
        order.setPayStatus(Orders.PAID);
        when(orderMapper.getById(33L)).thenReturn(order);
        OrdersRejectionDTO dto = new OrdersRejectionDTO();
        dto.setId(33L);
        dto.setRejectionReason("测试");

        OrderBusinessException ex = assertThrows(OrderBusinessException.class, () -> orderService.rejection(dto));

        assertEquals(MessageConstant.ORDER_STATUS_ERROR, ex.getMessage());
        verify(orderMapper, never()).updateStatusByIdAndStatus(any(), any(), any(), any());
        verify(orderMapper, never()).update(any());
        verify(weChatPayUtil, never()).refund(anyString(), anyString(), any(), any());
    }

    @Test
    void rejection_shouldThrowWhenConditionalUpdateAffectedZeroRows() throws Exception {
        Orders order = new Orders();
        order.setId(34L);
        order.setStatus(Orders.TO_BE_CONFIRMED);
        order.setPayStatus(Orders.PAID);
        when(orderMapper.getById(34L)).thenReturn(order);
        when(orderMapper.updateStatusByIdAndStatus(34L, Orders.TO_BE_CONFIRMED, Orders.CANCELLED, null)).thenReturn(0);
        OrdersRejectionDTO dto = new OrdersRejectionDTO();
        dto.setId(34L);
        dto.setRejectionReason("并发拒单");

        OrderBusinessException ex = assertThrows(OrderBusinessException.class, () -> orderService.rejection(dto));

        assertEquals(MessageConstant.ORDER_STATUS_ERROR, ex.getMessage());
        verify(weChatPayUtil, never()).refund(anyString(), anyString(), any(), any());
        verify(orderMapper, never()).update(any());
    }

    @Test
    void adminCancel_shouldCancelPaidConfirmedOrderAndRefund() throws Exception {
        Orders order = new Orders();
        order.setId(40L);
        order.setNumber("N40");
        order.setStatus(Orders.CONFIRMED);
        order.setPayStatus(Orders.PAID);
        when(orderMapper.getById(40L)).thenReturn(order);
        when(orderMapper.updateStatusByIdAndStatus(40L, Orders.CONFIRMED, Orders.CANCELLED, null)).thenReturn(1);
        OrdersCancelDTO dto = new OrdersCancelDTO();
        dto.setId(40L);
        dto.setCancelReason("餐厅备货不足");

        orderService.cancel(dto);

        verify(orderMapper).updateStatusByIdAndStatus(40L, Orders.CONFIRMED, Orders.CANCELLED, null);
        verify(weChatPayUtil).refund(eq("N40"), eq("N40"), any(BigDecimal.class), any(BigDecimal.class));
        ArgumentCaptor<Orders> captor = ArgumentCaptor.forClass(Orders.class);
        verify(orderMapper).update(captor.capture());
        Orders updated = captor.getValue();
        assertEquals(40L, updated.getId());
        assertEquals("餐厅备货不足", updated.getCancelReason());
        assertNotNull(updated.getCancelTime());
        assertEquals(Orders.REFUND, updated.getPayStatus());
    }

    @Test
    void adminCancel_shouldCancelUnpaidDeliveringOrderWithoutRefund() throws Exception {
        Orders order = new Orders();
        order.setId(41L);
        order.setNumber("N41");
        order.setStatus(Orders.DELIVERY_IN_PROGRESS);
        order.setPayStatus(Orders.UN_PAID);
        when(orderMapper.getById(41L)).thenReturn(order);
        when(orderMapper.updateStatusByIdAndStatus(41L, Orders.DELIVERY_IN_PROGRESS, Orders.CANCELLED, null)).thenReturn(1);
        OrdersCancelDTO dto = new OrdersCancelDTO();
        dto.setId(41L);
        dto.setCancelReason("顾客电话要求取消");

        orderService.cancel(dto);

        verify(orderMapper).updateStatusByIdAndStatus(41L, Orders.DELIVERY_IN_PROGRESS, Orders.CANCELLED, null);
        verify(weChatPayUtil, never()).refund(anyString(), anyString(), any(), any());
        ArgumentCaptor<Orders> captor = ArgumentCaptor.forClass(Orders.class);
        verify(orderMapper).update(captor.capture());
        assertEquals("顾客电话要求取消", captor.getValue().getCancelReason());
        assertNotNull(captor.getValue().getCancelTime());
        assertEquals(null, captor.getValue().getPayStatus());
    }

    @Test
    void adminCancel_shouldAllowToBeConfirmedOrder() throws Exception {
        Orders order = new Orders();
        order.setId(42L);
        order.setNumber("N42");
        order.setStatus(Orders.TO_BE_CONFIRMED);
        order.setPayStatus(Orders.PAID);
        when(orderMapper.getById(42L)).thenReturn(order);
        when(orderMapper.updateStatusByIdAndStatus(42L, Orders.TO_BE_CONFIRMED, Orders.CANCELLED, null)).thenReturn(1);
        OrdersCancelDTO dto = new OrdersCancelDTO();
        dto.setId(42L);
        dto.setCancelReason("超时未接单");

        orderService.cancel(dto);

        verify(orderMapper).updateStatusByIdAndStatus(42L, Orders.TO_BE_CONFIRMED, Orders.CANCELLED, null);
        verify(weChatPayUtil).refund(eq("N42"), eq("N42"), any(BigDecimal.class), any(BigDecimal.class));
    }

    @Test
    void adminCancel_shouldRejectCompletedOrder() throws Exception {
        Orders order = new Orders();
        order.setId(43L);
        order.setStatus(Orders.COMPLETED);
        order.setPayStatus(Orders.PAID);
        when(orderMapper.getById(43L)).thenReturn(order);
        OrdersCancelDTO dto = new OrdersCancelDTO();
        dto.setId(43L);
        dto.setCancelReason("测试");

        OrderBusinessException ex = assertThrows(OrderBusinessException.class, () -> orderService.cancel(dto));

        assertEquals(MessageConstant.ORDER_STATUS_ERROR, ex.getMessage());
        verify(orderMapper, never()).updateStatusByIdAndStatus(any(), any(), any(), any());
        verify(orderMapper, never()).update(any());
        verify(weChatPayUtil, never()).refund(anyString(), anyString(), any(), any());
    }

    @Test
    void adminCancel_shouldRejectPendingPaymentOrder() throws Exception {
        Orders order = new Orders();
        order.setId(44L);
        order.setStatus(Orders.PENDING_PAYMENT);
        order.setPayStatus(Orders.UN_PAID);
        when(orderMapper.getById(44L)).thenReturn(order);
        OrdersCancelDTO dto = new OrdersCancelDTO();
        dto.setId(44L);

        OrderBusinessException ex = assertThrows(OrderBusinessException.class, () -> orderService.cancel(dto));

        assertEquals(MessageConstant.ORDER_STATUS_ERROR, ex.getMessage());
        verify(orderMapper, never()).updateStatusByIdAndStatus(any(), any(), any(), any());
        verify(orderMapper, never()).update(any());
    }

    @Test
    void adminCancel_shouldThrowWhenOrderNotFound() throws Exception {
        when(orderMapper.getById(45L)).thenReturn(null);
        OrdersCancelDTO dto = new OrdersCancelDTO();
        dto.setId(45L);

        OrderBusinessException ex = assertThrows(OrderBusinessException.class, () -> orderService.cancel(dto));

        assertEquals(MessageConstant.ORDER_NOT_FOUND, ex.getMessage());
        verify(orderMapper, never()).update(any());
        verify(weChatPayUtil, never()).refund(anyString(), anyString(), any(), any());
    }

    @Test
    void adminCancel_shouldThrowWhenConditionalUpdateAffectedZeroRows() throws Exception {
        Orders order = new Orders();
        order.setId(46L);
        order.setStatus(Orders.CONFIRMED);
        order.setPayStatus(Orders.PAID);
        when(orderMapper.getById(46L)).thenReturn(order);
        when(orderMapper.updateStatusByIdAndStatus(46L, Orders.CONFIRMED, Orders.CANCELLED, null)).thenReturn(0);
        OrdersCancelDTO dto = new OrdersCancelDTO();
        dto.setId(46L);
        dto.setCancelReason("并发取消");

        OrderBusinessException ex = assertThrows(OrderBusinessException.class, () -> orderService.cancel(dto));

        assertEquals(MessageConstant.ORDER_STATUS_ERROR, ex.getMessage());
        verify(weChatPayUtil, never()).refund(anyString(), anyString(), any(), any());
        verify(orderMapper, never()).update(any());
    }
}
