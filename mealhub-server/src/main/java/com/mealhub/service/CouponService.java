package com.mealhub.service;

import com.mealhub.dto.CouponDTO;
import com.mealhub.dto.CouponPageQueryDTO;
import com.mealhub.entity.Coupon;
import com.mealhub.result.PageResult;
import com.mealhub.vo.CouponDiscountVO;
import com.mealhub.vo.UserCouponVO;

import java.math.BigDecimal;
import java.util.List;

public interface CouponService {

    /**
     * 新增优惠券
     */
    void create(CouponDTO couponDTO);

    /**
     * 编辑优惠券
     */
    void update(CouponDTO couponDTO);

    /**
     * 优惠券分页查询
     */
    PageResult pageQuery(CouponPageQueryDTO query);

    /**
     * 优惠券详情
     */
    Coupon getById(Long id);

    /**
     * 修改优惠券状态
     */
    void updateStatus(Integer status, Long id);

    /**
     * 列出所有可用的优惠券
     */
    List<Coupon> listAvailable();

    /**
     * 用户领取优惠券
     */
    void claim(Long couponId);

    /**
     * 列出用户所有优惠券
     */
    List<UserCouponVO> listMy(Integer status);

    /**
     * 下单前校验归属、门槛、有效期和状态，返回抵扣金额。
     */
    CouponDiscountVO validateForOrder(Long userId, Long userCouponId, BigDecimal originalAmount);

    /**
     * 订单落库事务内原子占用优惠券。
     */
    void useForOrder(Long userId, Long userCouponId, Long orderId);

    /**
     * 订单取消/拒单后恢复优惠券，幂等。
     */
    void restoreByOrderId(Long orderId);
}
