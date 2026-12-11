package com.mealhub.controller.admin;

import com.mealhub.dto.SeckillActivityDTO;
import com.mealhub.dto.SeckillPageQueryDTO;
import com.mealhub.result.PageResult;
import com.mealhub.result.Result;
import com.mealhub.service.SeckillService;
import com.mealhub.vo.SeckillActivityVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@RestController("adminSeckillController")
@RequestMapping("/admin/seckill")
@Slf4j
@Api(tags = "B端秒杀优惠券活动接口")
public class SeckillController {

    @Autowired
    private SeckillService seckillService;

    /**
     * 新增秒杀活动
     */
    @PostMapping
    @ApiOperation("新增秒杀活动")
    public Result<?> create(@RequestBody SeckillActivityDTO dto) {
        log.info("新增秒杀活动：{}", dto);
        seckillService.create(dto);
        return Result.success();
    }

    /**
     * 修改秒杀活动
     */
    @PutMapping
    @ApiOperation("修改秒杀活动")
    public Result<?> update(@RequestBody SeckillActivityDTO dto) {
        log.info("修改秒杀活动：{}", dto);
        seckillService.update(dto);
        return Result.success();
    }

    /**
     * 秒杀活动分页
     */
    @GetMapping("/page")
    @ApiOperation("秒杀活动分页")
    public Result<PageResult> page(SeckillPageQueryDTO query) {
        return Result.success(seckillService.pageQuery(query));
    }

    /**
     * 秒杀活动详情
     */
    @GetMapping("/{id}")
    @ApiOperation("秒杀活动详情")
    public Result<SeckillActivityVO> detail(@PathVariable Long id) {
        return Result.success(seckillService.getById(id));
    }

    /**
     * 秒杀活动上架/下架
     */
    @PostMapping("/status/{status}")
    @ApiOperation("秒杀活动上架/下架")
    public Result<?> updateStatus(@PathVariable Integer status, @RequestParam Long id) {
        seckillService.updateStatus(status, id);
        return Result.success();
    }
    /**
     * 同步Redis库存
     */

    @PostMapping("/{id}/syncStock")
    @ApiOperation("同步Redis库存")
    public Result<?> syncStock(@PathVariable Long id) {
        seckillService.syncStock(id);
        return Result.success();
    }
}
