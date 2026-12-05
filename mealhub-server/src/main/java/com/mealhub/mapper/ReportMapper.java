package com.mealhub.mapper;

import com.mealhub.dto.GoodsSalesDTO;
import com.mealhub.dto.OrderCountDTO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Mapper
public interface ReportMapper {

    /**
     * 查询指定日期、指定状态订单的营业额之和
     * @param date  格式 yyyy-MM-dd
     * @param status 订单状态
     * @return 该天营业额，无订单时为 null
     */
    @Select("select sum(amount) from orders where status = #{status} and checkout_time >= #{date} " +
            "and checkout_time < date_add(#{date}, interval 1 day)")
    BigDecimal getTurnoverByDate(@Param("date") String date, @Param("status") Integer status);

    /**
     * 查询指定时间范围内、已完成订单中菜品销量排名前10
     * @param begin  开始日期 yyyy-MM-dd
     * @param end    结束日期 yyyy-MM-dd
     * @param status 订单状态
     * @return 商品名称 + 销量
     */
    @Select("select od.name, sum(od.number) number from order_detail od, orders o " +
            "where od.order_id = o.id and o.status = #{status} " +
            "and o.checkout_time >= #{begin} and o.checkout_time < date_add(#{end}, interval 1 day) " +
            "group by od.name order by number desc limit 10")
    List<GoodsSalesDTO> getTop10(@Param("begin")String begin, @Param("end")String end, @Param("status")Integer status);

    /**
     * 查询指定时间以前注册的用户总数
     * @param begin 开始日期 yyyy-MM-dd
     * @return 注册用户总数
     */
    @Select("select count(*) from user where create_time < #{begin}")
    long getTotalUserByDate(LocalDate begin);

    /**
     * 查询指定日期当天注册的新增用户数
     * @param date 日期 yyyy-MM-dd
     * @return 当天新增用户数
     */
    @Select("select count(*) from user where create_time >= #{date} " +
            "and create_time < date_add(#{date}, interval 1 day)")
    long getNewUserByDate(@Param("date") LocalDate date);

    /**
     * 查询指定日期当天的订单总数和有效订单数
     * @param date 日期 yyyy-MM-dd
      * @return 当天订单总数和有效订单数，数组中两个元素分别表示订单总数和有效订单数
     */
    @Select("select count(*) total, ifnull(sum(status = 5), 0) valid " +
            "from orders " +
            "where order_time >= #{date} and order_time < date_add(#{date}, interval 1 day)")
    OrderCountDTO getOrderCountByDate(@Param("date") LocalDate date);

    /**
     * 查询指定日期范围、指定状态订单的营业额之和（含头含尾 [begin, end]）
     * @param begin  开始日期
     * @param end    结束日期
     * @param status 订单状态
     * @return 区间营业额，无订单时为 null
     */
    @Select("select sum(amount) from orders where status = #{status} and checkout_time >= #{begin} " +
            "and checkout_time < date_add(#{end}, interval 1 day)")
    BigDecimal getTurnoverByRange(@Param("begin") LocalDate begin, @Param("end") LocalDate end,
                                  @Param("status") Integer status);

    /**
     * 查询指定日期范围的订单总数和有效订单数（含头含尾 [begin, end]）
     * @param begin 开始日期
     * @param end   结束日期
     * @return 区间订单总数和有效订单数
     */
    @Select("select count(*) total, ifnull(sum(status = 5), 0) valid " +
            "from orders " +
            "where order_time >= #{begin} and order_time < date_add(#{end}, interval 1 day)")
    OrderCountDTO getOrderCountByRange(@Param("begin") LocalDate begin, @Param("end") LocalDate end);

    /**
     * 查询指定日期范围注册的新增用户数（含头含尾 [begin, end]）
     * @param begin 开始日期
     * @param end   结束日期
     * @return 区间新增用户数
     */
    @Select("select count(*) from user where create_time >= #{begin} " +
            "and create_time < date_add(#{end}, interval 1 day)")
    long getNewUserByRange(@Param("begin") LocalDate begin, @Param("end") LocalDate end);
}
