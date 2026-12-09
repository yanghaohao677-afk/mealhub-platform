package com.mealhub.controller.admin;

import com.mealhub.dto.UserBlacklistDTO;
import com.mealhub.dto.UserPageQueryDTO;
import com.mealhub.result.PageResult;
import com.mealhub.result.Result;
import com.mealhub.service.UserService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * B 端 C 端用户管理接口。
 *
 * <p>沿用现有 /admin/** JWT 认证，不额外引入角色权限体系。</p>
 */
@RestController
@RequestMapping("/admin/user")
@Slf4j
@Api(tags = "用户管理接口")
public class AdminUserController {

    @Autowired
    private UserService userService;

    /**
     * 分页查询 C 端用户。
     *
     * @param query 手机号、状态、分页参数
     * @return 用户分页结果
     */
    @GetMapping("/page")
    @ApiOperation("分页查询用户")
    public Result<PageResult> page(UserPageQueryDTO query) {
        log.info("分页查询用户：{}", query);
        return Result.success(userService.pageQuery(query));
    }

    /**
     * 拉黑指定用户。
     *
     * @param id   用户 id
     * @param dto  拉黑原因
     * @return 操作结果
     */
    @PutMapping("/{id}/blacklist")
    @ApiOperation("拉黑用户")
    public Result<?> blacklist(@PathVariable Long id, @RequestBody UserBlacklistDTO dto) {
        log.info("拉黑用户：id={}, reason={}", id, dto == null ? null : dto.getReason());
        userService.blacklist(id, dto == null ? null : dto.getReason());
        return Result.success();
    }

    /**
     * 解除指定用户的拉黑状态。
     *
     * @param id 用户 id
     * @return 操作结果
     */
    @PutMapping("/{id}/unblacklist")
    @ApiOperation("解除拉黑")
    public Result<?> unblacklist(@PathVariable Long id) {
        log.info("解除用户拉黑：id={}", id);
        userService.unblacklist(id);
        return Result.success();
    }
}
