package com.canteen.service.impl;

import com.canteen.dto.DailyOrderStatDTO;
import com.canteen.dto.DailyUserStatDTO;
import com.canteen.dto.GoodsSalesDTO;
import com.canteen.entity.Orders;
import com.canteen.mapper.OrderMapper;
import com.canteen.mapper.UserMapper;
import com.canteen.service.ReportService;
import com.canteen.vo.OrderReportVO;
import com.canteen.vo.SalesTop10ReportVO;
import com.canteen.vo.TurnoverReportVO;
import com.canteen.vo.UserReportVO;
import io.swagger.models.auth.In;
import org.apache.commons.lang3.StringUtils;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.OutputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ReportServiceImpl implements ReportService {
    @Autowired
    private OrderMapper orderMapper;
    @Autowired
    private UserMapper userMapper;
    /**
     * 营业额统计
     * @param begin
     * @param end
     * @return
     */
    @Override
    public TurnoverReportVO getTurnoverStatistics(LocalDate begin, LocalDate end) {
        //开始到结束期间的每一天
        List<LocalDate> dateList = buildDateList(begin, end);
        //按天聚合查询已完成订单金额，一次查询替代逐天查询
        List<DailyOrderStatDTO> stats = orderMapper.statsByDay(
                LocalDateTime.of(begin, LocalTime.MIN),
                LocalDateTime.of(end.plusDays(1), LocalTime.MIN),
                Orders.COMPLETED);
        Map<String, DailyOrderStatDTO> statMap = mapOrderStatsByDate(stats);

        List<Double> turnoverList = new ArrayList<>();
        for (LocalDate date : dateList) {
            DailyOrderStatDTO stat = statMap.get(date.toString());
            Double turnover = (stat == null || stat.getTurnover() == null) ? 0.0 : stat.getTurnover();
            turnoverList.add(turnover);
        }

        //将日期数据放入TurnoverReportVO对象中
        return TurnoverReportVO.builder()
                .dateList(StringUtils.join(dateList,","))
                .turnoverList(StringUtils.join(turnoverList,","))
                .build();
    }

    /**
     * 获取开始和结束时间的用户数据
     * @param begin
     * @param end
     * @return
     */
    @Override
    public UserReportVO getUserStatistics(LocalDate begin, LocalDate end) {
        List<LocalDate> dateList = buildDateList(begin, end);
        LocalDateTime queryBegin = LocalDateTime.of(begin, LocalTime.MIN);
        LocalDateTime queryEnd = LocalDateTime.of(end.plusDays(1), LocalTime.MIN);

        //区间开始前的总用户数，作为累计的起点
        Map<String, Object> beforeMap = new HashMap<>();
        beforeMap.put("end", queryBegin);
        Integer beforeUserCount = userMapper.countByMap(beforeMap);
        int totalUser = beforeUserCount == null ? 0 : beforeUserCount;

        //一次查出区间内每天的新增用户数
        Map<String, Integer> newUserMap = new HashMap<>();
        List<DailyUserStatDTO> dailyUsers = userMapper.countNewUserByDay(queryBegin, queryEnd);
        if (dailyUsers != null) {
            for (DailyUserStatDTO daily : dailyUsers) {
                if (daily != null && daily.getStatDate() != null) {
                    newUserMap.put(daily.getStatDate(),
                            daily.getNewUserCount() == null ? 0 : daily.getNewUserCount());
                }
            }
        }

        List<Integer> newUserList = new ArrayList<>();
        List<Integer> totalUserList = new ArrayList<>();
        for (LocalDate date : dateList) {
            int newUser = newUserMap.getOrDefault(date.toString(), 0);
            totalUser += newUser;
            newUserList.add(newUser);
            totalUserList.add(totalUser);
        }

        //封装结果数据
        return UserReportVO
                .builder()
                .dateList(StringUtils.join(dateList, ","))
                .totalUserList(StringUtils.join(totalUserList, ","))
                .newUserList(StringUtils.join(newUserList, ","))
                .build();

    }
    /**
     * 统计指定时间区间内的订单数据
     * @param begin
     * @param end
     * @return
     */
    public OrderReportVO getOrderStatistics(LocalDate begin, LocalDate end) {
        //存放从begin到end之间的每天对应的日期
        List<LocalDate> dateList = buildDateList(begin, end);
        //一次聚合查询代替逐天查询订单总数与有效订单数
        List<DailyOrderStatDTO> stats = orderMapper.statsByDay(
                LocalDateTime.of(begin, LocalTime.MIN),
                LocalDateTime.of(end.plusDays(1), LocalTime.MIN),
                Orders.COMPLETED);
        Map<String, DailyOrderStatDTO> statMap = mapOrderStatsByDate(stats);

        //存放每天的订单总数
        List<Integer> orderCountList = new ArrayList<>();
        //存放每天的有效订单数
        List<Integer> validOrderCountList = new ArrayList<>();
        int totalOrderCount = 0;
        int validOrderCount = 0;

        for (LocalDate date : dateList) {
            DailyOrderStatDTO stat = statMap.get(date.toString());
            int orderCount = (stat == null || stat.getTotalCount() == null) ? 0 : stat.getTotalCount();
            int validCount = (stat == null || stat.getValidOrderCount() == null) ? 0 : stat.getValidOrderCount();

            orderCountList.add(orderCount);
            validOrderCountList.add(validCount);
            totalOrderCount += orderCount;
            validOrderCount += validCount;
        }

        Double orderCompletionRate = 0.0;
        if(totalOrderCount != 0){
            //计算订单完成率
            orderCompletionRate = validOrderCount / (double) totalOrderCount;
        }

        return  OrderReportVO.builder()
                .dateList(StringUtils.join(dateList,","))
                .orderCountList(StringUtils.join(orderCountList,","))
                .validOrderCountList(StringUtils.join(validOrderCountList,","))
                .totalOrderCount(totalOrderCount)
                .validOrderCount(validOrderCount)
                .orderCompletionRate(orderCompletionRate)
                .build();
    }

    /**
     * 构造从begin到end（含两端）的日期列表
     */
    private List<LocalDate> buildDateList(LocalDate begin, LocalDate end) {
        List<LocalDate> dateList = new ArrayList<>();
        LocalDate current = begin;
        while (!current.isAfter(end)) {
            dateList.add(current);
            current = current.plusDays(1);
        }
        return dateList;
    }

    /**
     * 按日期字符串（yyyy-MM-dd）索引订单聚合结果
     */
    private Map<String, DailyOrderStatDTO> mapOrderStatsByDate(List<DailyOrderStatDTO> stats) {
        Map<String, DailyOrderStatDTO> statMap = new HashMap<>();
        if (stats != null) {
            for (DailyOrderStatDTO stat : stats) {
                if (stat != null && stat.getStatDate() != null) {
                    statMap.put(stat.getStatDate(), stat);
                }
            }
        }
        return statMap;
    }
    /**
     * 统计指定时间区间内的销量排名前10
     * @param begin
     * @param end
     * @return
     */
    public SalesTop10ReportVO getSalesTop10(LocalDate begin, LocalDate end) {
        LocalDateTime beginTime = LocalDateTime.of(begin, LocalTime.MIN);
        LocalDateTime endTime = LocalDateTime.of(end, LocalTime.MAX);

        List<GoodsSalesDTO> salesTop10 = orderMapper.getSalesTop10(beginTime, endTime);
        List<String> names = salesTop10.stream().map(GoodsSalesDTO::getName).collect(Collectors.toList());
        String nameList = StringUtils.join(names, ",");

        List<Integer> numbers = salesTop10.stream().map(GoodsSalesDTO::getNumber).collect(Collectors.toList());
        String numberList = StringUtils.join(numbers, ",");

        //封装返回结果数据
        return SalesTop10ReportVO
                .builder()
                .nameList(nameList)
                .numberList(numberList)
                .build();
    }

    /**
     * 导出营业额与订单统计报表，包含两个 sheet
     */
    @Override
    public void exportReport(LocalDate begin, LocalDate end, OutputStream outputStream) throws IOException {
        TurnoverReportVO turnoverReport = getTurnoverStatistics(begin, end);
        OrderReportVO orderReport = getOrderStatistics(begin, end);
        XSSFWorkbook workbook = new XSSFWorkbook();
        try {
            fillTurnoverSheet(workbook.createSheet("营业额统计"), turnoverReport);
            fillOrderSheet(workbook.createSheet("订单统计"), orderReport);
            workbook.write(outputStream);
            outputStream.flush();
        } finally {
            workbook.close();
        }
    }

    private void fillTurnoverSheet(Sheet sheet, TurnoverReportVO report) {
        Row header = sheet.createRow(0);
        header.createCell(0).setCellValue("日期");
        header.createCell(1).setCellValue("营业额");
        String[] dates = splitCsv(report.getDateList());
        String[] turnovers = splitCsv(report.getTurnoverList());
        for (int i = 0; i < dates.length; i++) {
            Row row = sheet.createRow(i + 1);
            row.createCell(0).setCellValue(dates[i]);
            row.createCell(1).setCellValue(i < turnovers.length ? parseDouble(turnovers[i]) : 0.0);
        }
    }

    private void fillOrderSheet(Sheet sheet, OrderReportVO report) {
        Row header = sheet.createRow(0);
        header.createCell(0).setCellValue("日期");
        header.createCell(1).setCellValue("订单总数");
        header.createCell(2).setCellValue("有效订单数");
        String[] dates = splitCsv(report.getDateList());
        String[] orderCounts = splitCsv(report.getOrderCountList());
        String[] validCounts = splitCsv(report.getValidOrderCountList());
        for (int i = 0; i < dates.length; i++) {
            Row row = sheet.createRow(i + 1);
            row.createCell(0).setCellValue(dates[i]);
            row.createCell(1).setCellValue(i < orderCounts.length ? parseInt(orderCounts[i]) : 0);
            row.createCell(2).setCellValue(i < validCounts.length ? parseInt(validCounts[i]) : 0);
        }
    }

    private String[] splitCsv(String csv) {
        if (StringUtils.isBlank(csv)) {
            return new String[0];
        }
        return csv.split(",");
    }

    private double parseDouble(String value) {
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    private int parseInt(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

}
