package com.canteen.service.impl;

import com.canteen.dto.DailyOrderStatDTO;
import com.canteen.dto.DailyUserStatDTO;
import com.canteen.entity.Orders;
import com.canteen.mapper.OrderMapper;
import com.canteen.mapper.UserMapper;
import com.canteen.vo.OrderReportVO;
import com.canteen.vo.TurnoverReportVO;
import com.canteen.vo.UserReportVO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReportServiceImplTest {

    @Mock
    private OrderMapper orderMapper;

    @Mock
    private UserMapper userMapper;

    @InjectMocks
    private ReportServiceImpl reportService;

    @Test
    void getTurnoverStatistics_shouldQueryOnceAndFillMissingDays() {
        LocalDate begin = LocalDate.of(2026, 12, 1);
        LocalDate end = LocalDate.of(2026, 12, 3);
        DailyOrderStatDTO stat = new DailyOrderStatDTO();
        stat.setStatDate("2026-12-02");
        stat.setTurnover(100.5);

        LocalDateTime expectBegin = LocalDateTime.of(begin, LocalTime.MIN);
        LocalDateTime expectEnd = LocalDateTime.of(end.plusDays(1), LocalTime.MIN);
        when(orderMapper.statsByDay(expectBegin, expectEnd, Orders.COMPLETED))
                .thenReturn(Collections.singletonList(stat));

        TurnoverReportVO result = reportService.getTurnoverStatistics(begin, end);

        assertEquals("2026-12-01,2026-12-02,2026-12-03", result.getDateList());
        assertEquals("0.0,100.5,0.0", result.getTurnoverList());
        verify(orderMapper, times(1)).statsByDay(expectBegin, expectEnd, Orders.COMPLETED);
        verifyNoMoreInteractions(orderMapper);
    }

    @Test
    void getOrderStatistics_shouldAggregateThirtyDaysWithOneQuery() {
        LocalDate begin = LocalDate.of(2026, 11, 1);
        LocalDate end = LocalDate.of(2026, 11, 30);
        DailyOrderStatDTO stat = new DailyOrderStatDTO();
        stat.setStatDate("2026-11-01");
        stat.setTotalCount(4);
        stat.setValidOrderCount(3);
        when(orderMapper.statsByDay(any(), any(), eq(Orders.COMPLETED)))
                .thenReturn(Collections.singletonList(stat));

        OrderReportVO result = reportService.getOrderStatistics(begin, end);

        assertEquals(30, result.getDateList().split(",").length);
        assertEquals(4, result.getTotalOrderCount());
        assertEquals(3, result.getValidOrderCount());
        assertEquals(0.75, result.getOrderCompletionRate());
        assertEquals("4,0,0", result.getOrderCountList().substring(0, 5));
        verify(orderMapper, times(1)).statsByDay(any(), any(), eq(Orders.COMPLETED));
        verifyNoMoreInteractions(orderMapper);
    }

    @Test
    void getUserStatistics_shouldUsePrefixCountAndRunningTotal() {
        LocalDate begin = LocalDate.of(2026, 12, 1);
        LocalDate end = LocalDate.of(2026, 12, 3);
        when(userMapper.countByMap(anyMap())).thenReturn(10);
        DailyUserStatDTO day1 = new DailyUserStatDTO();
        day1.setStatDate("2026-12-01");
        day1.setNewUserCount(2);
        DailyUserStatDTO day3 = new DailyUserStatDTO();
        day3.setStatDate("2026-12-03");
        day3.setNewUserCount(3);
        when(userMapper.countNewUserByDay(any(), any())).thenReturn(Arrays.asList(day1, day3));

        UserReportVO result = reportService.getUserStatistics(begin, end);

        assertEquals("2026-12-01,2026-12-02,2026-12-03", result.getDateList());
        assertEquals("2,0,3", result.getNewUserList());
        assertEquals("12,12,15", result.getTotalUserList());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map> mapCaptor = ArgumentCaptor.forClass(Map.class);
        verify(userMapper, times(1)).countByMap(mapCaptor.capture());
        assertEquals(LocalDateTime.of(begin, LocalTime.MIN), mapCaptor.getValue().get("end"));
        verify(userMapper, times(1)).countNewUserByDay(any(), any());
        verifyNoMoreInteractions(userMapper);
    }
}
