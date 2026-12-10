package com.mealhub.controller.admin;

import com.mealhub.dto.CouponDTO;
import com.mealhub.dto.CouponPageQueryDTO;
import com.mealhub.entity.Coupon;
import com.mealhub.result.PageResult;
import com.mealhub.result.Result;
import com.mealhub.service.CouponService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@RestController("adminCouponController")
@RequestMapping("/admin/coupon")
@Slf4j
@Api(tags = "B端优惠券接口")
public class CouponController {

    @Autowired
    private CouponService couponService;

    /*
     * 新增优惠券
     */
    @PostMapping
    @ApiOperation("新增优惠券")
    public Result<?> create(@RequestBody CouponDTO couponDTO) {
        log.info("新增优惠券：{}", couponDTO);
        couponService.create(couponDTO);
        return Result.success();
    }

    /*
     * 编辑优惠券
     */
    @PutMapping
    @ApiOperation("编辑优惠券")
    public Result<?> update(@RequestBody CouponDTO couponDTO) {
        log.info("编辑优惠券：{}", couponDTO);
        couponService.update(couponDTO);
        return Result.success();
    }

    /*
     * 优惠券分页查询
     */
    @GetMapping("/page")
    @ApiOperation("优惠券分页查询")
    public Result<PageResult> page(CouponPageQueryDTO query) {
        log.info("优惠券分页查询：{}", query);
        return Result.success(couponService.pageQuery(query));
    }

    /*
     * 优惠券详情
     */
    @GetMapping("/{id}")
    @ApiOperation("优惠券详情")
    public Result<Coupon> detail(@PathVariable Long id) {
        log.info("优惠券详情：{}", id);
        return Result.success(couponService.getById(id));
    }

    /*
     * 优惠券上架/下架
     */
    @PostMapping("/status/{status}")
    @ApiOperation("优惠券上架/下架")
    public Result<?> updateStatus(@PathVariable Integer status, @RequestParam Long id) {
        log.info("修改优惠券状态：status={}, id={}", status, id);
        couponService.updateStatus(status, id);
        return Result.success();
    }
}
