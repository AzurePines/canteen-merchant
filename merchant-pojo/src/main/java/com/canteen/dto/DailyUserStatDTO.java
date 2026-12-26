package com.canteen.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 用户按日新增统计结果
 */
@Data
public class DailyUserStatDTO implements Serializable {

    // 日期 yyyy-MM-dd
    private String statDate;

    // 当日新增用户数
    private Integer newUserCount;
}
