package com.mealhub.controller.user;

import com.mealhub.result.Result;
import com.mealhub.service.SeckillService;
import com.mealhub.vo.SeckillActivityVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController("userSeckillController")
@RequestMapping("/user/seckill")
@Slf4j
@Api(tags = "C端秒杀优惠券接口")
public class SeckillController {

    @Autowired
    private SeckillService seckillService;

    @GetMapping("/list")
    @ApiOperation("查询进行中的秒杀活动")
    public Result<List<SeckillActivityVO>> list() {
        return Result.success(seckillService.listActive());
    }

    @PostMapping("/{id}/claim")
    @ApiOperation("参与秒杀领取优惠券")
    public Result<?> claim(@PathVariable Long id) {
        log.info("参与秒杀活动：{}", id);
        seckillService.participate(id);
        return Result.success();
    }
}
