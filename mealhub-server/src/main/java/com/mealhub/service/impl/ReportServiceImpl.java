package com.mealhub.service.impl;

import com.mealhub.dto.DataOverViewQueryDTO;
import com.mealhub.dto.GoodsSalesDTO;
import com.mealhub.dto.OrderCountDTO;
import com.mealhub.entity.Orders;
import com.mealhub.mapper.ReportMapper;
import com.mealhub.service.ReportService;
import com.mealhub.exception.BaseException;
import com.mealhub.service.WorkSpaceService;
import com.mealhub.vo.*;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CreationHelper;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import javax.servlet.ServletOutputStream;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@Service
@Slf4j
public class ReportServiceImpl implements ReportService {

    @Autowired
    private ReportMapper reportMapper;
    @Autowired
    private WorkSpaceService workSpaceService;


    /**
     * 营业额统计
     */
    @Override
    public TurnoverReportVO turnoverStatistics(DataOverViewQueryDTO dataOverViewQueryDTO) {
        //查询每天的订单中 已完成（status = 5） + 结账时间在指定时间范围内的订单的付款金额总和
        LocalDate begin = dataOverViewQueryDTO.getBegin();
        LocalDate end = dataOverViewQueryDTO.getEnd();

        List<String> dateList = new ArrayList<>();
        List<String> turnoverList = new ArrayList<>();

        //按天循环，从begin到end（含end）
        for(LocalDate date = begin; !date.isAfter(end); date = date.plusDays(1)){
            dateList.add(date.toString());

            BigDecimal turnover = reportMapper.getTurnoverByDate(date.toString(), Orders.COMPLETED);
            //当前没有订单时 sum 返回 null， 兜底为 0
            turnoverList.add(turnover != null ? turnover.toString() : "0.0");
        }

        return TurnoverReportVO.builder()
                .dateList(String.join(",", dateList))
                .turnoverList(String.join(",", turnoverList))
                .build();
    }

    /**
     * 查询菜品销量排名 top 10
     */
    @Override
    public SalesTop10ReportVO getTop10(DataOverViewQueryDTO dataOverViewQueryDTO) {
        //查询指定时间内所有 已完成订单中，菜品数量总和排名前10的菜品
        String begin = dataOverViewQueryDTO.getBegin().toString();
        String end = dataOverViewQueryDTO.getEnd().toString();

        List<GoodsSalesDTO> top10 = reportMapper.getTop10(begin, end, Orders.COMPLETED);

        List<String> nameList = new ArrayList<>();
        List<String> numberList = new ArrayList<>();
        for(GoodsSalesDTO goodsSalesDTO : top10) {
            nameList.add(goodsSalesDTO.getName());
            numberList.add(String.valueOf(goodsSalesDTO.getNumber()));
        }

        return SalesTop10ReportVO.builder()
                .nameList(String.join(",", nameList))
                .numberList(String.join(",", numberList))
                .build();
    }

    /**
     * 用户统计
     */
    @Override
    public UserReportVO userStatistics(DataOverViewQueryDTO dataOverViewQueryDTO) {
        //统计每天新增用户数和累计用户数
        List<String> dateList = new ArrayList<>();
        List<String> totalUserList = new ArrayList<>();
        List<String> newUserList = new ArrayList<>();

        //先统计刚开始累计用户数（用户账号创建时间 <= begin）
        long totalUser = reportMapper.getTotalUserByDate(dataOverViewQueryDTO.getBegin());

        //按天循环，从begin到end（含end）
        for(LocalDate date = dataOverViewQueryDTO.getBegin(); !date.isAfter(dataOverViewQueryDTO.getEnd()); date = date.plusDays(1)){
            dateList.add(date.toString());

            //统计每天新增用户数
            long newUser = reportMapper.getNewUserByDate(date);
            //统计每天累计用户数
            totalUser += newUser;

            totalUserList.add(String.valueOf(totalUser));
            newUserList.add(String.valueOf(newUser));
        }

        return UserReportVO.builder()
                .dateList(String.join(",", dateList))
                .totalUserList(String.join(",", totalUserList))
                .newUserList(String.join(",", newUserList))
                .build();
    }

    /**
     * 订单统计
     */
    @Override
    public OrderReportVO orderStatistics(DataOverViewQueryDTO dataOverViewQueryDTO) {
        //先查询每天都得统计的数据：日期，订单数，有效订单数
        //总的还要统计：订单总数，有效订单数，订单完成率
        List<String> dateList = new ArrayList<>();
        List<String> orderCountList = new ArrayList<>();
        List<String> validOrderCountList = new ArrayList<>();

        int totalOrderCount = 0;
        int totalValidOrderCount = 0;

        for(LocalDate date = dataOverViewQueryDTO.getBegin(); !date.isAfter(dataOverViewQueryDTO.getEnd()); date = date.plusDays(1)){
            dateList.add(date.toString());

            //查询每天的订单数和有效订单数
            OrderCountDTO orderCount = reportMapper.getOrderCountByDate(date);

            totalOrderCount += orderCount.getTotal();
            totalValidOrderCount += orderCount.getValid();

            orderCountList.add(String.valueOf(orderCount.getTotal()));
            validOrderCountList.add(String.valueOf(orderCount.getValid()));
        }

        //统计订单完成率
        double orderCompletionRate = totalOrderCount == 0 ? 0.0 :
                (double) totalValidOrderCount / totalOrderCount;

        return OrderReportVO.builder()
                .dateList(String.join(",", dateList))
                .orderCountList(String.join(",", orderCountList))
                .validOrderCountList(String.join(",", validOrderCountList))
                .totalOrderCount(totalOrderCount)
                .validOrderCount(totalValidOrderCount)
                .orderCompletionRate(orderCompletionRate)
                .build();
    }

    /**
     * 导出运营数据报表（POI 从零生成，不依赖任何模板文件）
     * @param response
     */
    @Override
    public void exportBusinessData(HttpServletResponse response) {
        //计算开始和结束时间：[今天-30, 今天-1]，共30个完整自然日（不含今天，与“近N天”报表口径一致）
        LocalDate begin = LocalDate.now().minusDays(30);
        LocalDate end = LocalDate.now().minusDays(1);

        //概览数据：整个时间区间聚合
        BusinessDataVO overview = workSpaceService.getBusinessDataFor30Days(begin, end);

        //明细数据：逐日预先查好
        List<LocalDate> dates = new ArrayList<>();
        List<BusinessDataVO> dailyList = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            LocalDate date = begin.plusDays(i);
            dates.add(date);
            dailyList.add(workSpaceService.getBusinessData(date));
        }

        //try-with-resources 保证 workbook 与输出流一定被关闭
        try (XSSFWorkbook excel = new XSSFWorkbook();
             ServletOutputStream out = response.getOutputStream()) {

            Sheet sheet = excel.createSheet("运营数据报表");
            CreationHelper helper = excel.getCreationHelper();

            // ---- 样式（POI 样式为工作簿级，统一创建后复用）----
            CellStyle titleStyle = excel.createCellStyle();
            titleStyle.setFont(boldFont(excel, (short) 18));
            titleStyle.setAlignment(HorizontalAlignment.CENTER);
            titleStyle.setVerticalAlignment(VerticalAlignment.CENTER);

            CellStyle timeStyle = excel.createCellStyle();
            timeStyle.setAlignment(HorizontalAlignment.RIGHT);

            CellStyle sectionStyle = borderedCenter(excel);
            sectionStyle.setFont(boldFont(excel, (short) 12));
            sectionStyle.setFillForegroundColor(IndexedColors.LIGHT_YELLOW.getIndex());
            sectionStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            CellStyle headerStyle = borderedCenter(excel);
            headerStyle.setFont(boldFont(excel, (short) 11));
            headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            CellStyle cellStyle = borderedCenter(excel);

            CellStyle moneyStyle = borderedCenter(excel);
            moneyStyle.setDataFormat(helper.createDataFormat().getFormat("¥#,##0.00"));

            CellStyle percentStyle = borderedCenter(excel);
            percentStyle.setDataFormat(helper.createDataFormat().getFormat("0.00%"));

            CellStyle intStyle = borderedCenter(excel);
            intStyle.setDataFormat(helper.createDataFormat().getFormat("0"));

            // ---- 第1行：标题（合并 B1:G1）----
            Row row0 = sheet.createRow(0);
            row0.setHeightInPoints(30);
            putText(row0, 1, "运营数据报表", titleStyle);
            for (int c = 2; c <= 6; c++) putText(row0, c, null, titleStyle);
            sheet.addMergedRegion(new CellRangeAddress(0, 0, 1, 6));

            // ---- 第2行：时间范围（合并 B2:G2）----
            Row row1 = sheet.createRow(1);
            putText(row1, 1, "时间：" + begin + "至" + end, timeStyle);
            for (int c = 2; c <= 6; c++) putText(row1, c, null, timeStyle);
            sheet.addMergedRegion(new CellRangeAddress(1, 1, 1, 6));

            // ---- 第3行：概览数据（合并 B3:G3）----
            Row row2 = sheet.createRow(2);
            putText(row2, 1, "概览数据", sectionStyle);
            for (int c = 2; c <= 6; c++) putText(row2, c, null, sectionStyle);
            sheet.addMergedRegion(new CellRangeAddress(2, 2, 1, 6));

            // ---- 第4行：营业额 / 订单完成率 / 新增用户数 ----
            Row row3 = sheet.createRow(3);
            putText(row3, 1, "营业额", cellStyle);
            putNumber(row3, 2, overview.getTurnover(), moneyStyle);
            putText(row3, 3, "订单完成率", cellStyle);
            putNumber(row3, 4, overview.getOrderCompletionRate(), percentStyle);
            putText(row3, 5, "新增用户数", cellStyle);
            putNumber(row3, 6, toDouble(overview.getNewUsers()), intStyle);

            // ---- 第5行：有效订单 / 平均客单价 ----
            Row row4 = sheet.createRow(4);
            putText(row4, 1, "有效订单", cellStyle);
            putNumber(row4, 2, toDouble(overview.getValidOrderCount()), intStyle);
            putText(row4, 3, "平均客单价", cellStyle);
            putNumber(row4, 4, overview.getUnitPrice(), moneyStyle);
            putText(row4, 5, null, cellStyle);
            putText(row4, 6, null, cellStyle);

            // ---- 第6行：明细数据（合并 B6:G6）----
            Row row5 = sheet.createRow(5);
            putText(row5, 1, "明细数据", sectionStyle);
            for (int c = 2; c <= 6; c++) putText(row5, c, null, sectionStyle);
            sheet.addMergedRegion(new CellRangeAddress(5, 5, 1, 6));

            // ---- 第7行：明细表头 ----
            Row row6 = sheet.createRow(6);
            String[] headers = {"日期", "营业额", "有效订单", "订单完成率", "平均客单价", "新增用户数"};
            for (int c = 0; c < headers.length; c++) {
                putText(row6, 1 + c, headers[c], headerStyle);
            }

            // ---- 第8行起：30天明细 ----
            for (int i = 0; i < 30; i++) {
                BusinessDataVO d = dailyList.get(i);
                Row r = sheet.createRow(7 + i);
                putText(r, 1, dates.get(i).toString(), cellStyle);
                putNumber(r, 2, d.getTurnover(), moneyStyle);
                putNumber(r, 3, toDouble(d.getValidOrderCount()), intStyle);
                putNumber(r, 4, d.getOrderCompletionRate(), percentStyle);
                putNumber(r, 5, d.getUnitPrice(), moneyStyle);
                putNumber(r, 6, toDouble(d.getNewUsers()), intStyle);
            }

            // ---- 列宽 ----
            for (int c = 1; c <= 6; c++) {
                sheet.setColumnWidth(c, 16 * 256);
            }

            excel.write(out);
            out.flush();
        } catch (IOException e) {
            log.error("导出运营数据报表失败", e);
            throw new BaseException("导出运营数据报表失败");
        }
    }

    /**
     * 写文本单元格
     */
    private Cell putText(Row row, int col, String text, CellStyle style) {
        Cell cell = row.createCell(col);
        if (text != null) {
            cell.setCellValue(text);
        }
        if (style != null) {
            cell.setCellStyle(style);
        }
        return cell;
    }

    /**
     * 写数字单元格（显示格式由 style 的 dataFormat 决定）
     */
    private Cell putNumber(Row row, int col, Double value, CellStyle style) {
        Cell cell = row.createCell(col);
        if (value != null) {
            cell.setCellValue(value);
        }
        if (style != null) {
            cell.setCellStyle(style);
        }
        return cell;
    }

    /**
     * 细边框 + 水平/垂直居中 的基础样式
     */
    private CellStyle borderedCenter(Workbook wb) {
        CellStyle s = wb.createCellStyle();
        s.setBorderTop(BorderStyle.THIN);
        s.setBorderBottom(BorderStyle.THIN);
        s.setBorderLeft(BorderStyle.THIN);
        s.setBorderRight(BorderStyle.THIN);
        s.setAlignment(HorizontalAlignment.CENTER);
        s.setVerticalAlignment(VerticalAlignment.CENTER);
        return s;
    }

    /**
     * 创建加粗字体
     */
    private Font boldFont(Workbook wb, short sizeInPoints) {
        Font font = wb.createFont();
        font.setBold(true);
        font.setFontHeightInPoints(sizeInPoints);
        return font;
    }

    /**
     * Integer 转 Double，便于统一写入数字单元格，null 安全
     */
    private Double toDouble(Integer value) {
        return value == null ? null : value.doubleValue();
    }
}
