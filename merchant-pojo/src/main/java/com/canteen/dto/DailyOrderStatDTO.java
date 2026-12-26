package com.canteen.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 订单按日聚合统计结果
 */
@Data
public class DailyOrderStatDTO implements Serializable {

    // 日期 yyyy-MM-dd
    private String statDate;

    // 当日订单总数
    private Integer totalCount;

    // 当日已完成订单数
    private Integer validOrderCount;

    // 当日已完成订单金额合计
    private Double turnover;
}
