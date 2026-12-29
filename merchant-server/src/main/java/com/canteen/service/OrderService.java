package com.canteen.service;

import com.canteen.dto.OrdersCancelDTO;
import com.canteen.dto.OrdersConfirmDTO;
import com.canteen.dto.OrdersPageQueryDTO;
import com.canteen.dto.OrdersPaymentDTO;
import com.canteen.dto.OrdersRejectionDTO;
import com.canteen.dto.OrdersSubmitDTO;
import com.canteen.result.PageResult;
import com.canteen.vo.OrderPaymentVO;
import com.canteen.vo.OrderStatisticsVO;
import com.canteen.vo.OrderSubmitVO;
import com.canteen.vo.OrderVO;

public interface OrderService {
    /**
     * 用户下单
     * @param ordersSubmitDTO
     * @return
     */
    OrderSubmitVO submit(OrdersSubmitDTO ordersSubmitDTO);

    /**
     * 查询订单详情
     * @param id
     * @return
     */
    OrderVO getById(Long id);

    /**
     * 取消订单
     * @param id
     */
    void cancel(Long id) throws Exception;

    /**
     * 分页查询历史订单
     * @param page
     * @param pageSize
     * @param status
     * @return
     */
    PageResult pageQueryUser(int page, int pageSize, Integer status);

    /**
     * 订单支付
     * @param ordersPaymentDTO
     * @return
     */
    OrderPaymentVO payment(OrdersPaymentDTO ordersPaymentDTO) throws Exception;

    /**
     * 支付成功，修改订单状态
     * @param outTradeNo
     */
    void paySuccess(String outTradeNo);

    /**
     * 再来一单
     * @param id
     */
    void repetition(Long id);

    /**
     * 客户催单
     * @param id
     */
    void reminder(Long id);

    /**
     * 管理端订单条件分页查询
     * @param ordersPageQueryDTO
     * @return
     */
    PageResult conditionSearch(OrdersPageQueryDTO ordersPageQueryDTO);

    /**
     * 统计各个状态的订单数量
     * @return
     */
    OrderStatisticsVO statistics();

    /**
     * 管理端接单
     * @param ordersConfirmDTO
     */
    void confirm(OrdersConfirmDTO ordersConfirmDTO);

    /**
     * 管理端派送订单
     * @param id
     */
    void delivery(Long id);

    /**
     * 管理端完成订单
     * @param id
     */
    void complete(Long id);

    /**
     * 管理端拒单
     * @param ordersRejectionDTO
     */
    void rejection(OrdersRejectionDTO ordersRejectionDTO) throws Exception;

    /**
     * 管理端取消订单
     * @param ordersCancelDTO
     */
    void cancel(OrdersCancelDTO ordersCancelDTO) throws Exception;
}
