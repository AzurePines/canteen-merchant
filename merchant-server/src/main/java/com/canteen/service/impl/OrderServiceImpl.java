package com.canteen.service.impl;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.canteen.constant.MessageConstant;
import com.canteen.context.BaseContext;
import com.canteen.dto.OrdersCancelDTO;
import com.canteen.dto.OrdersConfirmDTO;
import com.canteen.dto.OrdersPageQueryDTO;
import com.canteen.dto.OrdersPaymentDTO;
import com.canteen.dto.OrdersRejectionDTO;
import com.canteen.dto.OrdersSubmitDTO;
import com.canteen.entity.*;
import com.canteen.exception.AddressBookBusinessException;
import com.canteen.exception.OrderBusinessException;
import com.canteen.exception.ShoppingCartBusinessException;
import com.canteen.mapper.*;
import com.canteen.result.PageResult;
import com.canteen.result.Result;
import com.canteen.service.OrderService;
import com.canteen.service.ShoppingCartService;
import com.canteen.utils.PageParamUtil;
import com.canteen.utils.WeChatPayUtil;
import com.canteen.vo.OrderPaymentVO;
import com.canteen.vo.OrderStatisticsVO;
import com.canteen.vo.OrderSubmitVO;
import com.canteen.vo.OrderVO;
import com.canteen.websocket.WebSocketServer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.annotation.Order;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

@Service
@Slf4j
public class OrderServiceImpl implements OrderService {

    private static final String ORDER_SUBMIT_KEY_PREFIX = "order:submit:";
    private static final long ORDER_SUBMIT_INTERVAL_SECONDS = 5L;
    private static final DateTimeFormatter ORDER_NUMBER_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");
    private static final AtomicInteger ORDER_NUMBER_SEQUENCE = new AtomicInteger(0);

    @Autowired
    private OrderMapper orderMapper;
    @Autowired
    private OrderDetailMapper orderDetailMapper;
    @Autowired
    private ShoppingCartMapper shoppingCartMapper;
    @Autowired
    private AddressBookMapper addressBookMapper;
    @Autowired
    private UserMapper userMapper;
    @Autowired
    private WeChatPayUtil weChatPayUtil;
    @Autowired
    private WebSocketServer webSocketServer;
    @Autowired
    private RedisTemplate redisTemplate;
    @Autowired
    @Qualifier("orderPushExecutor")
    private Executor orderPushExecutor;
    /**
     * 用户下单
     * @param ordersSubmitDTO
     * @return
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderSubmitVO submit(OrdersSubmitDTO ordersSubmitDTO) {
        Long userId = BaseContext.getCurrentId();
        // 同一用户 5 秒内重复提交订单直接拦截
        Boolean firstSubmit = redisTemplate.opsForValue()
                .setIfAbsent(ORDER_SUBMIT_KEY_PREFIX + userId, "1", ORDER_SUBMIT_INTERVAL_SECONDS, TimeUnit.SECONDS);
        if (!Boolean.TRUE.equals(firstSubmit)) {
            throw new OrderBusinessException(MessageConstant.ORDER_REPEAT_SUBMIT);
        }
        //处理异常(地址薄为空或者购物车为空)
        //获取数据库里的地址数据
        AddressBook addressBook = addressBookMapper.getById(ordersSubmitDTO.getAddressBookId());
        if(addressBook == null){
            //为空抛出异常
            throw new AddressBookBusinessException(MessageConstant.ADDRESS_BOOK_IS_NULL);
        }
        //判断购物车是否为空
        ShoppingCart shoppingCart = new ShoppingCart();
        shoppingCart.setUserId(userId);
        List<ShoppingCart> shoppingCarts = shoppingCartMapper.list(shoppingCart);
        if(shoppingCarts == null || shoppingCarts.size() == 0){
            //为空抛出异常
            throw new ShoppingCartBusinessException(MessageConstant.SHOPPING_CART_IS_NULL);
        }
        // 订单金额由服务端按购物车明细重新计算，不直接使用前端传入的 amount
        BigDecimal orderAmount = BigDecimal.ZERO;
        for (ShoppingCart cart : shoppingCarts) {
            if (cart.getAmount() != null && cart.getNumber() != null) {
                orderAmount = orderAmount.add(cart.getAmount().multiply(BigDecimal.valueOf(cart.getNumber())));
            }
        }
        if (ordersSubmitDTO.getPackAmount() != null && ordersSubmitDTO.getPackAmount() > 0) {
            orderAmount = orderAmount.add(BigDecimal.valueOf(ordersSubmitDTO.getPackAmount()));
        }
        //向订单表中插入数据
        Orders orders = new Orders();
        // 打包费/餐具数量在 DTO 里是包装类型，为空时直接复制到实体基本类型会抛异常，这里单独做默认值处理
        BeanUtils.copyProperties(ordersSubmitDTO, orders, "packAmount", "tablewareNumber");
        orders.setPackAmount(ordersSubmitDTO.getPackAmount() == null ? 0 : ordersSubmitDTO.getPackAmount());
        orders.setTablewareNumber(ordersSubmitDTO.getTablewareNumber() == null ? 0 : ordersSubmitDTO.getTablewareNumber());
        orders.setAmount(orderAmount);
        orders.setUserId(userId);
        orders.setStatus(Orders.PENDING_PAYMENT);
        orders.setOrderTime(LocalDateTime.now());
        //订单号：时间戳 + 自增序列 + 用户id，避免同毫秒并发下单撞号
        orders.setNumber(generateOrderNumber(userId));
        orders.setPhone(addressBook.getPhone());
        // 新订单支付状态为未支付（0），不能与订单状态常量混用
        orders.setPayStatus(Orders.UN_PAID);
        //收货人
        orders.setConsignee(addressBook.getConsignee());
        //向数据库中插入数据，获取订单主键
        orderMapper.insert(orders);

        //向订单明细表里插入n条数据
        List<OrderDetail> orderDetails = new ArrayList<>();
        for (ShoppingCart cart : shoppingCarts) {
            //创建订单明细对象
            OrderDetail orderDetail = new OrderDetail();
            BeanUtils.copyProperties(cart, orderDetail);
            //设置当前订单明细关联的订单id
            orderDetail.setOrderId(orders.getId());
            orderDetails.add(orderDetail);
        }
        //批量插入数据
        orderDetailMapper.insertBatch(orderDetails);

        //清空购物车
        shoppingCartMapper.deleteByUserId(userId);
        //构建orderSubmitVO对象
        OrderSubmitVO orderSubmitVO = OrderSubmitVO.builder()
                .orderTime(orders.getOrderTime())
                //获取订单id
                .id(orders.getId())
                .orderNumber(orders.getNumber())
                .orderAmount(orders.getAmount())
                .build();
        return orderSubmitVO;
    }

    /**
     * 生成订单号：17 位时间戳 + 4 位自增序列 + 用户id
     */
    static String generateOrderNumber(Long userId) {
        String timePart = LocalDateTime.now().format(ORDER_NUMBER_TIME_FORMATTER);
        int sequence = ORDER_NUMBER_SEQUENCE.getAndUpdate(value -> (value + 1) % 10000);
        return timePart + String.format("%04d", sequence) + (userId == null ? "0" : userId);
    }

    /**
     * 查询订单详情
     * @param id
     * @return
     */
    @Override
    public OrderVO getById(Long id) {
        OrderVO orderVO = new OrderVO();
        //根据id查询订单
        Orders orders = orderMapper.getById(id);
        if (orders == null) {
            throw new OrderBusinessException(MessageConstant.ORDER_NOT_FOUND);
        }
        // 校验订单归属，只能查看自己的订单
        if (!Objects.equals(orders.getUserId(), BaseContext.getCurrentId())) {
            throw new OrderBusinessException(MessageConstant.ORDER_ACCESS_DENIED);
        }
        //根据id查询订单详情
        List<OrderDetail> orderDetail = orderDetailMapper.getById(orders.getId());

        BeanUtils.copyProperties(orders, orderVO);
        orderVO.setOrderDetailList(orderDetail);
        return orderVO;
    }

    /**
     * 取消订单
     * @param id
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long id) throws Exception {
        // 根据id查询订单
        Orders ordersDB = orderMapper.getById(id);

        // 校验订单是否存在
        if (ordersDB == null) {
            throw new OrderBusinessException(MessageConstant.ORDER_NOT_FOUND);
        }

        // 校验订单归属，只能取消自己的订单
        if (!Objects.equals(ordersDB.getUserId(), BaseContext.getCurrentId())) {
            throw new OrderBusinessException(MessageConstant.ORDER_ACCESS_DENIED);
        }

        //订单状态 1待付款 2待接单 3已接单 4派送中 5已完成 6已取消
        // 仅待付款、待接单状态允许用户取消，显式白名单判断，避免拆箱和魔法数字
        Integer status = ordersDB.getStatus();
        boolean cancellable = Orders.PENDING_PAYMENT.equals(status) || Orders.TO_BE_CONFIRMED.equals(status);
        if (!cancellable) {
            throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }

        Orders orders = new Orders();
        orders.setId(ordersDB.getId());

        // 订单处于待接单状态下取消，需要进行退款
        if (Orders.TO_BE_CONFIRMED.equals(status)) {
            //调用微信支付退款接口
            weChatPayUtil.refund(
                    ordersDB.getNumber(), //商户订单号
                    ordersDB.getNumber(), //商户退款单号
                    new BigDecimal(0.01),//退款金额，单位 元
                    new BigDecimal(0.01));//原订单金额

            //支付状态修改为 退款
            orders.setPayStatus(Orders.REFUND);
        }

        // 更新订单状态、取消原因、取消时间
        orders.setStatus(Orders.CANCELLED);
        orders.setCancelReason("用户取消");
        orders.setCancelTime(LocalDateTime.now());
        orderMapper.update(orders);
    }

    /**
     * 分页查询历史订单
     * @param pageNum
     * @param pageSize
     * @param status
     * @return
     */
    @Override
    public PageResult pageQueryUser(int pageNum, int pageSize, Integer status) {
        //设置分页
        PageHelper.startPage(PageParamUtil.normalizePage(pageNum), PageParamUtil.normalizePageSize(pageSize));
        OrdersPageQueryDTO ordersPageQueryDTO = new OrdersPageQueryDTO();
        ordersPageQueryDTO.setStatus(status);
        ordersPageQueryDTO.setUserId(BaseContext.getCurrentId());
        // 分页条件查询
        Page<Orders> page = orderMapper.pageQuery(ordersPageQueryDTO);

        List<OrderVO> list = new ArrayList();
        // 查询出订单明细，并封装入OrderVO进行响应
        if (page != null && page.getTotal() > 0) {
            for (Orders orders : page) {
                Long orderId = orders.getId();// 订单id

                // 查询订单明细
                List<OrderDetail> orderDetails = orderDetailMapper.getById(orderId);

                OrderVO orderVO = new OrderVO();
                BeanUtils.copyProperties(orders, orderVO);
                orderVO.setOrderDetailList(orderDetails);
                orderVO.setOrderDishes(buildOrderDishes(orderDetails));

                list.add(orderVO);
            }
        }
        return new PageResult(page.getTotal(), list);
    }

    /**
     * 管理端订单条件分页查询
     *
     * @param ordersPageQueryDTO
     * @return
     */
    @Override
    public PageResult conditionSearch(OrdersPageQueryDTO ordersPageQueryDTO) {
        PageHelper.startPage(PageParamUtil.normalizePage(ordersPageQueryDTO.getPage()),
                PageParamUtil.normalizePageSize(ordersPageQueryDTO.getPageSize()));
        Page<Orders> page = orderMapper.pageQuery(ordersPageQueryDTO);

        List<OrderVO> list = new ArrayList<>();
        if (page != null && page.getTotal() > 0) {
            for (Orders orders : page) {
                OrderVO orderVO = new OrderVO();
                BeanUtils.copyProperties(orders, orderVO);
                List<OrderDetail> orderDetails = orderDetailMapper.getById(orders.getId());
                orderVO.setOrderDetailList(orderDetails);
                // 拼接成“菜品名*数量;”的格式，方便列表页直接展示
                orderVO.setOrderDishes(buildOrderDishes(orderDetails));
                list.add(orderVO);
            }
        }
        return new PageResult(page == null ? 0 : page.getTotal(), list);
    }

    /**
     * 拼接订单菜品信息，格式“菜品名*数量;”
     */
    private static String buildOrderDishes(List<OrderDetail> orderDetails) {
        StringBuilder orderDishes = new StringBuilder();
        if (orderDetails != null) {
            for (OrderDetail detail : orderDetails) {
                orderDishes.append(detail.getName()).append("*").append(detail.getNumber()).append(";");
            }
        }
        return orderDishes.toString();
    }

    /**
     * 统计各个状态的订单数量
     *
     * @return
     */
    @Override
    public OrderStatisticsVO statistics() {
        OrderStatisticsVO orderStatisticsVO = new OrderStatisticsVO();
        orderStatisticsVO.setToBeConfirmed(countByStatus(Orders.TO_BE_CONFIRMED));
        orderStatisticsVO.setConfirmed(countByStatus(Orders.CONFIRMED));
        orderStatisticsVO.setDeliveryInProgress(countByStatus(Orders.DELIVERY_IN_PROGRESS));
        return orderStatisticsVO;
    }

    private Integer countByStatus(Integer status) {
        Map<String, Object> map = new HashMap<>();
        map.put("status", status);
        Integer count = orderMapper.countByMap(map);
        return count == null ? 0 : count;
    }

    /**
     * 管理端接单，只允许待接单状态的订单接单
     *
     * @param ordersConfirmDTO
     */
    @Override
    public void confirm(OrdersConfirmDTO ordersConfirmDTO) {
        Orders ordersDB = orderMapper.getById(ordersConfirmDTO.getId());
        if (ordersDB == null) {
            throw new OrderBusinessException(MessageConstant.ORDER_NOT_FOUND);
        }
        if (!Orders.TO_BE_CONFIRMED.equals(ordersDB.getStatus())) {
            throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }
        int rows = orderMapper.updateStatusByIdAndStatus(ordersDB.getId(), Orders.TO_BE_CONFIRMED, Orders.CONFIRMED, null);
        if (rows == 0) {
            throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }
    }

    /**
     * 管理端派送订单，只允许已接单状态的订单派送
     *
     * @param id
     */
    @Override
    public void delivery(Long id) {
        Orders ordersDB = orderMapper.getById(id);
        if (ordersDB == null) {
            throw new OrderBusinessException(MessageConstant.ORDER_NOT_FOUND);
        }
        if (!Orders.CONFIRMED.equals(ordersDB.getStatus())) {
            throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }
        int rows = orderMapper.updateStatusByIdAndStatus(id, Orders.CONFIRMED, Orders.DELIVERY_IN_PROGRESS, null);
        if (rows == 0) {
            throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }
    }

    /**
     * 管理端完成订单，只允许派送中状态的订单完成
     *
     * @param id
     */
    @Override
    public void complete(Long id) {
        Orders ordersDB = orderMapper.getById(id);
        if (ordersDB == null) {
            throw new OrderBusinessException(MessageConstant.ORDER_NOT_FOUND);
        }
        if (!Orders.DELIVERY_IN_PROGRESS.equals(ordersDB.getStatus())) {
            throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }
        int rows = orderMapper.updateStatusByIdAndStatus(id, Orders.DELIVERY_IN_PROGRESS, Orders.COMPLETED, LocalDateTime.now());
        if (rows == 0) {
            throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }
    }

    /**
     * 管理端拒单，仅待接单状态的订单可以拒绝
     *
     * @param ordersRejectionDTO
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rejection(OrdersRejectionDTO ordersRejectionDTO) throws Exception {
        Orders ordersDB = orderMapper.getById(ordersRejectionDTO.getId());
        if (ordersDB == null) {
            throw new OrderBusinessException(MessageConstant.ORDER_NOT_FOUND);
        }
        if (!Orders.TO_BE_CONFIRMED.equals(ordersDB.getStatus())) {
            throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }
        // 条件更新：只有仍处于待接单的订单才会被取消，避免并发重复拒单
        int rows = orderMapper.updateStatusByIdAndStatus(ordersDB.getId(), Orders.TO_BE_CONFIRMED, Orders.CANCELLED, null);
        if (rows == 0) {
            throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }
        Orders orders = new Orders();
        orders.setId(ordersDB.getId());
        // 已支付订单需要退款并把支付状态改为退款
        if (Orders.PAID.equals(ordersDB.getPayStatus())) {
            weChatPayUtil.refund(
                    ordersDB.getNumber(), //商户订单号
                    ordersDB.getNumber(), //商户退款单号
                    new BigDecimal(0.01),//退款金额，单位 元
                    new BigDecimal(0.01));//原订单金额
            orders.setPayStatus(Orders.REFUND);
        }
        orders.setRejectionReason(ordersRejectionDTO.getRejectionReason());
        orders.setCancelTime(LocalDateTime.now());
        orderMapper.update(orders);
    }

    /**
     * 管理端取消订单，待接单、已接单、派送中的订单可以取消
     *
     * @param ordersCancelDTO
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(OrdersCancelDTO ordersCancelDTO) throws Exception {
        Orders ordersDB = orderMapper.getById(ordersCancelDTO.getId());
        if (ordersDB == null) {
            throw new OrderBusinessException(MessageConstant.ORDER_NOT_FOUND);
        }
        Integer status = ordersDB.getStatus();
        boolean cancellable = Orders.TO_BE_CONFIRMED.equals(status)
                || Orders.CONFIRMED.equals(status)
                || Orders.DELIVERY_IN_PROGRESS.equals(status);
        if (!cancellable) {
            throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }
        // 条件更新：只有状态未被并发流转的订单才会被取消
        int rows = orderMapper.updateStatusByIdAndStatus(ordersDB.getId(), status, Orders.CANCELLED, null);
        if (rows == 0) {
            throw new OrderBusinessException(MessageConstant.ORDER_STATUS_ERROR);
        }
        Orders orders = new Orders();
        orders.setId(ordersDB.getId());
        // 已支付订单需要退款并把支付状态改为退款
        if (Orders.PAID.equals(ordersDB.getPayStatus())) {
            weChatPayUtil.refund(
                    ordersDB.getNumber(), //商户订单号
                    ordersDB.getNumber(), //商户退款单号
                    new BigDecimal(0.01),//退款金额，单位 元
                    new BigDecimal(0.01));//原订单金额
            orders.setPayStatus(Orders.REFUND);
        }
        orders.setCancelReason(ordersCancelDTO.getCancelReason());
        orders.setCancelTime(LocalDateTime.now());
        orderMapper.update(orders);
    }

    /**
     * 订单支付
     *
     * @param ordersPaymentDTO
     * @return
     */
    public OrderPaymentVO payment(OrdersPaymentDTO ordersPaymentDTO) throws Exception {
        // 当前登录用户id
        Long userId = BaseContext.getCurrentId();
        User user = userMapper.getById(userId);

        //调用微信支付接口，生成预支付交易单
        JSONObject jsonObject = weChatPayUtil.pay(
                ordersPaymentDTO.getOrderNumber(), //商户订单号
                new BigDecimal(0.01), //支付金额，单位 元
                "餐饮商家后台订单", //商品描述
                user.getOpenid() //微信用户的openid
        );

        if (jsonObject.getString("code") != null && jsonObject.getString("code").equals("ORDERPAID")) {
            throw new OrderBusinessException("该订单已支付");
        }

        OrderPaymentVO vo = jsonObject.toJavaObject(OrderPaymentVO.class);
        vo.setPackageStr(jsonObject.getString("package"));

        return vo;
    }

    /**
     * 支付成功，修改订单状态
     *
     * @param outTradeNo
     */
    @Transactional(rollbackFor = Exception.class)
    public void paySuccess(String outTradeNo) {
        // 根据订单号查询订单
        Orders ordersDB = orderMapper.getByNumber(outTradeNo);
        if (ordersDB == null) {
            return;
        }
        // 微信回调可能重复推送：已支付或订单已不在待付款状态时直接返回
        if (Orders.PAID.equals(ordersDB.getPayStatus()) || !Orders.PENDING_PAYMENT.equals(ordersDB.getStatus())) {
            return;
        }
        // 条件更新：只有待付款且未支付的订单才会被更新，影响行数为 0 说明已被并发回调处理过
        int rows = orderMapper.updatePaidByNumber(outTradeNo, Orders.TO_BE_CONFIRMED, Orders.PAID, LocalDateTime.now());
        if (rows == 0) {
            return;
        }
        //通过wesocket向客户端浏览器推送消息 type orderId content
        Map map = new HashMap();
        map.put("type",1);  //1表示来单提醒 2表示客户催单
        map.put("orderId",ordersDB.getId());
        map.put("content","订单号" + outTradeNo);
        String json = JSON.toJSONString(map);
        Runnable pushTask = () -> {
            try {
                webSocketServer.sendToAllClient(json);
            } catch (Exception e) {
                log.warn("订单支付成功消息推送失败，订单号：{}，原因：{}", outTradeNo, e.getMessage());
            }
        };
        // 推送放到事务提交后异步执行，避免事务回滚后仍通知前端或推送阻塞事务提交
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    orderPushExecutor.execute(pushTask);
                }
            });
        } else {
            orderPushExecutor.execute(pushTask);
        }
    }

    /**
     * 再来一单
     * @param id
     */
    @Override
    public void repetition(Long id) {
        // 查询当前用户id
        Long userId = BaseContext.getCurrentId();

        // 根据订单id查询当前订单详情
        List<OrderDetail> orderDetailList = orderDetailMapper.getById(id);

        // 将订单详情对象转换为购物车对象
        List<ShoppingCart> shoppingCartList = orderDetailList.stream().map(x -> {
            ShoppingCart shoppingCart = new ShoppingCart();

            // 将原订单详情里面的菜品信息重新复制到购物车对象中
            BeanUtils.copyProperties(x, shoppingCart, "id");
            shoppingCart.setUserId(userId);
            shoppingCart.setCreateTime(LocalDateTime.now());

            return shoppingCart;
        }).collect(Collectors.toList());

        // 将购物车对象批量添加到数据库
        shoppingCartMapper.insertBatch(shoppingCartList);
    }

    /**
     * 客户催单
     * @param id
     */
    @Override
    public void reminder(Long id) {
        // 根据id查询订单
        Orders ordersDB = orderMapper.getById(id);

        // 校验订单是否存在
        if (ordersDB == null) {
            throw new OrderBusinessException(MessageConstant.ORDER_NOT_FOUND);
        }
        //通过wesocket向客户端浏览器推送消息 type orderId content
        Map map = new HashMap();
        map.put("type",2);  //1表示来单提醒 2表示客户催单
        map.put("orderId",ordersDB.getId());
        map.put("content","订单号" + ordersDB.getNumber());
        String json = JSON.toJSONString(map);
        webSocketServer.sendToAllClient(json);
    }


}
