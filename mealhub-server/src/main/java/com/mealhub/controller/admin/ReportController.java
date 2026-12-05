package com.mealhub.controller.admin;

import com.mealhub.dto.DataOverViewQueryDTO;
import com.mealhub.result.Result;
import com.mealhub.service.ReportService;
import com.mealhub.vo.OrderReportVO;
import com.mealhub.vo.SalesTop10ReportVO;
import com.mealhub.vo.TurnoverReportVO;
import com.mealhub.vo.UserReportVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.http.HttpServletResponse;

/**
 * 报表相关
 */
@RestController
@RequestMapping("/admin/report")
@Slf4j
@Api(tags = "报表相关")
public class ReportController {

    @Autowired
    private ReportService reportService;

    /**
     * 营业额统计
     */
    @GetMapping("/turnoverStatistics")
    @ApiOperation("营业额统计")
    public Result<TurnoverReportVO> turnoverStatistics(DataOverViewQueryDTO dataOverViewQueryDTO) {
        log.info("营业额统计，开始时间：{}，结束时间：{}", dataOverViewQueryDTO.getBegin(), dataOverViewQueryDTO.getEnd());
        TurnoverReportVO turnoverReportVO = reportService.turnoverStatistics(dataOverViewQueryDTO);
        return Result.success(turnoverReportVO);
    }

    /**
     * 查询销量排名 top 10 接口
     */
    @GetMapping("/top10")
    @ApiOperation("查询销量排名 top 10 接口")
    public Result<SalesTop10ReportVO> getTop10(DataOverViewQueryDTO dataOverViewQueryDTO) {
        log.info("查询销量排名 top 10 接口，开始时间：{}，结束时间：{}",
                dataOverViewQueryDTO.getBegin(), dataOverViewQueryDTO.getEnd());
        SalesTop10ReportVO salesTop10ReportVO = reportService.getTop10(dataOverViewQueryDTO);
        return Result.success(salesTop10ReportVO);
    }

    /**
     * 用户统计
     */
    @GetMapping("/userStatistics")
    @ApiOperation("用户统计接口")
    public Result<UserReportVO> userStatistics(DataOverViewQueryDTO dataOverViewQueryDTO) {
        log.info("用户统计接口，开始时间：{}，结束时间：{}", dataOverViewQueryDTO.getBegin(), dataOverViewQueryDTO.getEnd());
        UserReportVO userReportVO = reportService.userStatistics(dataOverViewQueryDTO);
        return Result.success(userReportVO);
    }

    /**
     * 订单统计
     */
    @GetMapping("/ordersStatistics")
    @ApiOperation("订单统计")
    public Result<OrderReportVO> orderStatistics(DataOverViewQueryDTO dataOverViewQueryDTO) {
        log.info("订单统计，开始时间：{}，结束时间：{}", dataOverViewQueryDTO.getBegin(), dataOverViewQueryDTO.getEnd());
        OrderReportVO orderReportVO = reportService.orderStatistics(dataOverViewQueryDTO);
        return Result.success(orderReportVO);
    }

    /**
     * 导出运营数据报表
     *
     * @param response
     */
    @GetMapping("/export")
    @ApiOperation("导出运营数据报表")
    public void export(HttpServletResponse response) {
        log.info("导出运营数据报表");
        reportService.exportBusinessData(response);
    }
}
