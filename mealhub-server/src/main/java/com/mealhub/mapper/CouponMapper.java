package com.mealhub.mapper;

import com.github.pagehelper.Page;
import com.mealhub.dto.CouponPageQueryDTO;
import com.mealhub.entity.Coupon;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface CouponMapper {

    /**
     * 新增优惠券
     */
    void insert(Coupon coupon);

    /**
     * 修改优惠券
     */
    void update(Coupon coupon);

    /**
     * 根据id查询优惠券
     */
    Coupon getById(Long id);

    /**
     * 分页查询优惠券
     */
    Page<Coupon> pageQuery(CouponPageQueryDTO query);

    /**
     * 查询当前用户可领取的已上架优惠券：在领取时间内、未领完、未被当前用户领取。
     */
    List<Coupon> listAvailable(@Param("userId") Long userId, @Param("now") LocalDateTime now);

    /**
     * 修改优惠券状态
     */
    @Update("update coupon set status = #{status}, update_time = now(), update_user = #{updateUser} " +
            "where id = #{id}")
    int updateStatus(@Param("id") Long id,
                     @Param("status") Integer status,
                     @Param("updateUser") Long updateUser);

    /**
     * 原子领取库存：仅在已上架、领取时间内、未领完时把 claimed_count + 1。
     * 返回 0 表示券不存在、已下架、不在领取时间或已领完。
     */
    @Update("update coupon set claimed_count = claimed_count + 1 " +
            "where id = #{id} and status = 1 " +
            "and #{now} between claim_start_time and claim_end_time " +
            "and use_end_time > #{now} " +
            "and (total_count = 0 or claimed_count < total_count)")
    int claimStock(@Param("id") Long id, @Param("now") LocalDateTime now);

    /**
     * 将优惠券标记为秒杀券，普通领取接口不再允许领取。
     */
    @Update("update coupon set is_seckill = 1, update_time = now() where id = #{id}")
    int markSeckill(@Param("id") Long id);
}
