package com.mealhub.service;

import com.mealhub.dto.DataOverViewQueryDTO;
import com.mealhub.vo.OrderReportVO;
import com.mealhub.vo.SalesTop10ReportVO;
import com.mealhub.vo.TurnoverReportVO;
import com.mealhub.vo.UserReportVO;

import javax.servlet.http.HttpServletResponse;

public interface ReportService {

    /**
     * 营业额统计
     */
    TurnoverReportVO turnoverStatistics(DataOverViewQueryDTO dataOverViewQueryDTO);

    /**
     * 查询销量排名 top 10
     */
    SalesTop10ReportVO getTop10(DataOverViewQueryDTO dataOverViewQueryDTO);

    /**
     * 用户统计
     */
    UserReportVO userStatistics(DataOverViewQueryDTO dataOverViewQueryDTO);

    /**
     * 订单统计
     */
    OrderReportVO orderStatistics(DataOverViewQueryDTO dataOverViewQueryDTO);

    /**
     * 导出运营数据报表
     * @param response
     */
    void exportBusinessData(HttpServletResponse response);
}
