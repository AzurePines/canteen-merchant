package com.canteen.service;

import com.canteen.vo.OrderReportVO;
import com.canteen.vo.SalesTop10ReportVO;
import com.canteen.vo.TurnoverReportVO;
import com.canteen.vo.UserReportVO;

import java.io.IOException;
import java.io.OutputStream;
import java.time.LocalDate;

public interface ReportService {

    /**
     * 获取开始和结束时间的营业额数据
     * @param begin
     * @param end
     * @return
     */
    TurnoverReportVO getTurnoverStatistics(LocalDate begin, LocalDate end);

    /**
     * 获取开始和结束时间的用户数据
     * @param begin
     * @param end
     * @return
     */
    UserReportVO getUserStatistics(LocalDate begin, LocalDate end);

    /**
     * 统计指定时间区间内的订单数据
     * @param begin
     * @param end
     * @return
     */
    OrderReportVO getOrderStatistics(LocalDate begin, LocalDate end);

    /**
     * 统计指定时间区间内的销量排名前10
     * @param begin
     * @param end
     * @return
     */
    SalesTop10ReportVO getSalesTop10(LocalDate begin, LocalDate end);

    /**
     * 导出营业额与订单统计报表到输出流
     * @param begin
     * @param end
     * @param outputStream
     * @return 两个 sheet：营业额统计、订单统计
     */
    void exportReport(LocalDate begin, LocalDate end, OutputStream outputStream) throws IOException;
}
