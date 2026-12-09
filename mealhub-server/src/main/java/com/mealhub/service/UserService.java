package com.mealhub.service;

import com.mealhub.dto.UserLoginDTO;
import com.mealhub.dto.UserPageQueryDTO;
import com.mealhub.entity.User;
import com.mealhub.result.PageResult;

public interface UserService {

    /**
     * 微信登录；黑名单用户会被拒绝。
     *
     * @param userLoginDTO 微信登录参数
     * @return 登录用户
     */
    User wxLogin(UserLoginDTO userLoginDTO);

    /**
     * C 端 JWT 拦截器使用的状态校验。
     *
     * @param userId 用户 id
     * @throws com.mealhub.exception.UserNotFoundException   用户不存在
     * @throws com.mealhub.exception.UserBlacklistedException 用户已拉黑
     */
    void checkStatus(Long userId);

    /**
     * B 端用户分页查询。
     *
     * @param query 筛选和分页参数
     * @return 分页结果
     */
    PageResult pageQuery(UserPageQueryDTO query);

    /**
     * 拉黑用户；仅正常状态可拉黑。
     *
     * @param id     用户 id
     * @param reason 拉黑原因
     */
    void blacklist(Long id, String reason);

    /**
     * 解除拉黑；仅已拉黑状态可解封。
     *
     * @param id 用户 id
     */
    void unblacklist(Long id);
}
