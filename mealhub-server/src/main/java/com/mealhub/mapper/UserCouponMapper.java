package com.mealhub.mapper;

import com.mealhub.entity.UserCoupon;
import com.mealhub.vo.UserCouponVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface UserCouponMapper {

    void insert(UserCoupon userCoupon);

    /**
     * 按用户和领取记录 id 查询，避免越权使用他人的券。
     */
    UserCoupon getByIdAndUser(@Param("id") Long id, @Param("userId") Long userId);

    /**
     * 原子占用优惠券：仅未使用、当前在可用期、属于当前用户时更新为已使用。
     * 返回 0 表示已被其他订单占用或已过期。
     */
    int useCoupon(@Param("id") Long id,
                  @Param("userId") Long userId,
                  @Param("orderId") Long orderId,
                  @Param("now") LocalDateTime now);

    /**
     * 订单取消/拒单后恢复优惠券。已过期则标记为过期，否则恢复为未使用。
     * 仅处理 status=2（已使用）的记录，重复调用不会重复恢复。
     */
    int restoreByOrderId(@Param("orderId") Long orderId, @Param("now") LocalDateTime now);

    List<UserCouponVO> listMy(@Param("userId") Long userId,
                              @Param("status") Integer status,
                              @Param("now") LocalDateTime now);
}
