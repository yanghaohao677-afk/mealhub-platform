package com.mealhub.controller.admin;

import com.mealhub.dto.SetmealDTO;
import com.mealhub.dto.SetmealPageQueryDTO;
import com.mealhub.result.PageResult;
import com.mealhub.result.Result;
import com.mealhub.service.SetmealService;
import com.mealhub.vo.SetmealVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/admin/setmeal")
@Slf4j
@Api(tags = "套餐接口")
public class SetmealController {

    @Autowired
    private SetmealService setmealService;

    /**
     * 新增套餐
     */
    @PostMapping()
    @ApiOperation(value = "新增套餐")
    public Result<?> save(@RequestBody SetmealDTO setmealDTO) {
        log.info("新增套餐：{}", setmealDTO);
        setmealService.save(setmealDTO);
        return Result.success();
    }

    /**
     * 套餐分页查询
     */
    @GetMapping("/page")
    @ApiOperation(value = "套餐分页查询")
    public Result<PageResult> page(SetmealPageQueryDTO setmealPageQueryDTO) {
        log.info("套餐分页查询：{} ", setmealPageQueryDTO);
        return Result.success(setmealService.pageQuery(setmealPageQueryDTO));
    }

    /**
     * 批量删除套餐
     */
    @DeleteMapping()
    @ApiOperation(value = "批量删除套餐")
    public Result<?> delete(@RequestParam List<Long> ids) {
        log.info("批量删除套餐：{}", ids);
        setmealService.delete(ids);
        return Result.success();
    }

    /**
     * 根据id查询套餐
     */
    @GetMapping("/{id}")
    @ApiOperation(value = "根据id查询套餐")
    public Result<SetmealVO> getById(@PathVariable Long id) {
        log.info("根据id查询套餐：{}", id);
        return Result.success(setmealService.getById(id));
    }

    /**
     * 修改套餐
     */
    @PutMapping
    @ApiOperation(value = "修改套餐")
    public Result<?> update(@RequestBody SetmealDTO setmealDTO) {
        log.info("修改套餐：{}", setmealDTO);
        setmealService.update(setmealDTO);
        return Result.success();
    }

    /**
     * 套餐起售停售
     */
    @PostMapping("/status/{status}")
    @ApiOperation(value = "套餐起售停售")
    public Result<?> updateStatus(@RequestParam Long id, @PathVariable Integer status) {
        log.info("套餐起售停售：id{} status{}", id, status);
        setmealService.updateStatus(id, status);
        return Result.success();
    }
}
