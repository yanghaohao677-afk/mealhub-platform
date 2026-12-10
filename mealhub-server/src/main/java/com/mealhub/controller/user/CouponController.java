package com.mealhub.controller.user;

import com.mealhub.entity.Coupon;
import com.mealhub.result.Result;
import com.mealhub.service.CouponService;
import com.mealhub.vo.UserCouponVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController("userCouponController")
@RequestMapping("/user/coupon")
@Slf4j
@Api(tags = "C端优惠券接口")
public class CouponController {

    @Autowired
    private CouponService couponService;

    /**
     * 查询可领取优惠券
     */
    @GetMapping("/available")
    @ApiOperation("查询可领取优惠券")
    public Result<List<Coupon>> available() {
        return Result.success(couponService.listAvailable());
    }

    /**
     * 领取优惠券
     */
    @PostMapping("/{id}/claim")
    @ApiOperation("领取优惠券")
    public Result<?> claim(@PathVariable Long id) {
        log.info("领取优惠券ID：{}", id);
        couponService.claim(id);
        return Result.success();
    }

    /**
     * 查询我的优惠券
     */
    @GetMapping("/my")
    @ApiOperation("查询我的优惠券")
    public Result<List<UserCouponVO>> my(@RequestParam(required = false) Integer status) {
        return Result.success(couponService.listMy(status));
    }
}
