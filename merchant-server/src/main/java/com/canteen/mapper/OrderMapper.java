package com.canteen.mapper;

import com.github.pagehelper.Page;
import com.canteen.dto.DailyOrderStatDTO;
import com.canteen.dto.GoodsSalesDTO;
import com.canteen.dto.OrdersPageQueryDTO;
import com.canteen.entity.Orders;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.springframework.core.annotation.Order;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Mapper
public interface OrderMapper {
    /**
     * 插入订单数据
     * @param orders
     */
    void insert(Orders orders);

    /**
     * 根据id查询订单
     * @param id
     * @return
     */
    @Select("select * from orders where id = #{id}")
    Orders getById(Long id);

    /**
     * 分页条件查询
     * @param ordersPageQueryDTO
     * @return
     */
    Page<Orders> pageQuery(OrdersPageQueryDTO ordersPageQueryDTO);

    /**
     * 根据订单号查询订单
     * @param orderNumber
     */
    @Select("select * from orders where number = #{orderNumber}")
    Orders getByNumber(String orderNumber);

    /**
     * 修改订单信息
     * @param orders
     */
    void update(Orders orders);

    /**
     * 支付成功后更新订单状态，只更新待付款且未支付的订单，返回影响行数
     * @param number 订单号
     * @param status 更新后的订单状态
     * @param payStatus 更新后的支付状态
     * @param checkoutTime 结账时间
     * @return 影响行数
     */
    int updatePaidByNumber(@Param("number") String number,
                           @Param("status") Integer status,
                           @Param("payStatus") Integer payStatus,
                           @Param("checkoutTime") LocalDateTime checkoutTime);

    /**
     * 按当前状态条件更新订单状态，防止并发重复流转
     * @param id 订单id
     * @param currentStatus 当前状态
     * @param newStatus 新状态
     * @param deliveryTime 送达时间，可为空
     * @return 影响行数
     */
    int updateStatusByIdAndStatus(@Param("id") Long id,
                                  @Param("currentStatus") Integer currentStatus,
                                  @Param("newStatus") Integer newStatus,
                                  @Param("deliveryTime") LocalDateTime deliveryTime);

    /**
     * 根据订单状态和下单时间
     * @param status
     * @param time
     * @return
     */
    @Select("select * from orders where status = #{status} and order_time < #{time}")
    List<Orders> getByStatusAndOrderTimeLT(Integer status, LocalDateTime time);

    /**
     * 获取当天营业额
     * @param map
     * @return
     */
    Double sumByMap(Map map);

    /**
     * 根据动态条件统计订单数量
     * @param map
     * @return
     */
    Integer countByMap(Map map);

    /**
     * 统计指定时间区间内的销量排名前10
     * @param begin
     * @param end
     * @return
     */
    List<GoodsSalesDTO> getSalesTop10(LocalDateTime begin, LocalDateTime end);

    /**
     * 按天聚合订单总数、有效订单数与营业额
     * @param begin 开始时间（含）
     * @param end 结束时间（不含）
     * @param completedStatus 已完成状态值
     * @return 每天一条聚合记录
     */
    List<DailyOrderStatDTO> statsByDay(@Param("begin") LocalDateTime begin,
                                       @Param("end") LocalDateTime end,
                                       @Param("completedStatus") Integer completedStatus);
}
