package com.mealhub.service.impl;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.mealhub.constant.MessageConstant;
import com.mealhub.dto.UserLoginDTO;
import com.mealhub.entity.User;
import com.mealhub.exception.LoginFailedException;
import com.mealhub.mapper.UserMapper;
import com.mealhub.properties.WeChatProperties;
import com.mealhub.service.UserService;
import com.mealhub.utils.HttpClientUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

@Slf4j
@Service
public class UserServiceImpl implements UserService {

    //微信服务接口地址
    private static final String WX_LOGIN_URL = "https://api.weixin.qq.com/sns/jscode2session";

    @Autowired
    private WeChatProperties weChatProperties;
    @Autowired
    private UserMapper userMapper;

    //本地开发/演示开关：未配置小程序 appid/secret 时置为 true，跳过调用微信服务
    @Value("${mealhub.wechat.mock-login:false}")
    private boolean mockLogin;

    /**
     * 微信登录
     * @param userLoginDTO
     * @return
     */
    public User wxLogin(UserLoginDTO userLoginDTO) {
        //先通过code获取access_token和openid
        String openid = mockLogin ? getMockOpenid(userLoginDTO.getCode()) : getOpenid(userLoginDTO.getCode());

        //判断openid是否为空，如果为空表示登录失败
        if (openid == null) {
            throw new LoginFailedException(MessageConstant.LOGIN_FAILED);
        }

        //判断当前用户是否为新用户
        User user = userMapper.getByOpenId(openid);

        //如果为新用户，自动完成注册
        if(user == null){
            user = User.builder()
                    .openid(openid)
                    .createTime(LocalDateTime.now())
                    .build();
            userMapper.insert(user);
        }

        //返回这个用户对象
        return user;
    }

    /**
     * 本地开发/演示用的 mock openid：按前端传入的 code 派生一个稳定 openid，
     * 使同一个 code 反复登录时命中同一个用户，从而可在无小程序环境下跑通 C 端链路。
     * 生产环境必须保持 mealhub.wechat.mock-login=false。
     * @param code
     * @return
     */
    private String getMockOpenid(String code) {
        String suffix = (code == null || code.isEmpty()) ? "default" : code;
        String openid = "mock-openid-" + suffix;
        log.warn("微信登录处于 mock 模式（mealhub.wechat.mock-login=true），已跳过 jscode2session 调用，openid：{}", openid);
        return openid;
    }

    /**
     * 调用微信接口服务，获取微信用户的openid
     * @param code
     * @return
     */
    private String getOpenid(String code){
        //调用微信接口服务，获得当前微信用户的openid
        Map<String, String> map = new HashMap<>();
        map.put("appid",weChatProperties.getAppid());
        map.put("secret",weChatProperties.getSecret());
        map.put("js_code",code);
        map.put("grant_type","authorization_code");
        String json = HttpClientUtil.doGet(WX_LOGIN_URL, map);

        //微信接口异常时 doGet 返回空串，需判空避免 NPE，统一走登录失败提示
        if (json == null || json.isEmpty()) {
            return null;
        }
        JSONObject jsonObject = JSON.parseObject(json);
        if (jsonObject == null) {
            return null;
        }
        String openid = jsonObject.getString("openid");
        return openid;
    }
}
