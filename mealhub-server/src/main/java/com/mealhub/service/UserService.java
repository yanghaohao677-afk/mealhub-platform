package com.mealhub.service;

import com.mealhub.dto.UserLoginDTO;
import com.mealhub.entity.User;

public interface UserService {

    /**
     * 微信登录
     * @param userLoginDTO
     * @return
     */
    User wxLogin(UserLoginDTO userLoginDTO);
}
