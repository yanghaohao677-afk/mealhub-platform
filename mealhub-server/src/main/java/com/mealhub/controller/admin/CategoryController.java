package com.mealhub.controller.admin;

import com.mealhub.dto.CategoryDTO;
import com.mealhub.dto.CategoryPageQueryDTO;
import com.mealhub.entity.Category;
import com.mealhub.result.PageResult;
import com.mealhub.result.Result;
import com.mealhub.service.CategoryService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;


@RestController
@RequestMapping("/admin/category")
@Slf4j
@Api(tags = "分类接口")
public class CategoryController {

    @Autowired
    private CategoryService categoryService;

    @PostMapping()
    @ApiOperation(value = "新增分类")
    public Result<?> add(@RequestBody CategoryDTO categoryDTO) {
        log.info("新增分类：{}", categoryDTO);

        categoryService.add(categoryDTO);

        return Result.success();
    }

    @PutMapping()
    @ApiOperation(value = "修改分类")
    public Result<?> update(@RequestBody CategoryDTO categoryDTO) {
        log.info("修改分类：{}", categoryDTO);

        categoryService.update(categoryDTO);

        return Result.success();
    }

    @PostMapping("/status/{status}")
    @ApiOperation(value = "启用禁用分类")
    public Result<?> updateStatus(@PathVariable Integer status, @RequestParam Long id) {
        log.info("修改分类状态：status = {}, id = {}", status, id);

        categoryService.updateStatus(Category.builder().id(id).status(status).build());

        return Result.success();
    }

    @DeleteMapping()
    @ApiOperation(value = "删除分类")
    public Result<?> delete(@RequestParam Long id) {
        log.info("删除分类：{}", id);

        categoryService.deleteById(id);

        return Result.success();
    }

    @GetMapping("/page")
    @ApiOperation(value = "分页查询分类")
    public Result<PageResult> page(CategoryPageQueryDTO categoryPageQueryDTO) {
        log.info("分页查询分类：{}", categoryPageQueryDTO);
        return Result.success(categoryService.page(categoryPageQueryDTO));
    }

    @GetMapping("/list")
    @ApiOperation(value = "动态查询分类")
    public Result<?> list(Integer type) {
        log.info("动态查询分类：{}", type);
        return Result.success(categoryService.list(type));
    }

}
