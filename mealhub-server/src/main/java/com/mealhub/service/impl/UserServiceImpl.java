package com.mealhub.service.impl;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.mealhub.cache.UserStatusCacheService;
import com.mealhub.constant.MessageConstant;
import com.mealhub.context.BaseContext;
import com.mealhub.dto.UserLoginDTO;
import com.mealhub.dto.UserPageQueryDTO;
import com.mealhub.entity.User;
import com.mealhub.exception.BaseException;
import com.mealhub.exception.LoginFailedException;
import com.mealhub.exception.UserNotFoundException;
import com.mealhub.mapper.EmployeeMapper;
import com.mealhub.mapper.UserMapper;
import com.mealhub.properties.WeChatProperties;
import com.mealhub.result.PageResult;
import com.mealhub.service.UserService;
import com.mealhub.utils.HttpClientUtil;
import com.mealhub.vo.UserVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
public class UserServiceImpl implements UserService {

    //微信服务接口地址
    private static final String WX_LOGIN_URL = "https://api.weixin.qq.com/sns/jscode2session";

    @Autowired
    private WeChatProperties weChatProperties;
    @Autowired
    private UserMapper userMapper;
    @Autowired
    private EmployeeMapper employeeMapper;
    @Autowired
    private UserStatusCacheService userStatusCacheService;

    //本地开发/演示开关：未配置小程序 appid/secret 时置为 true，跳过调用微信服务
    @Value("${mealhub.wechat.mock-login:false}")
    private boolean mockLogin;

    /**
     * 微信登录；新用户自动注册并默认正常状态，黑名单用户拒绝登录。
     *
     * @param userLoginDTO 微信登录参数
     * @return 登录用户
     */
    @Override
    public User wxLogin(UserLoginDTO userLoginDTO) {
        //先通过code获取access_token和openid
        String openid = mockLogin ? getMockOpenid(userLoginDTO.getCode()) : getOpenid(userLoginDTO.getCode());

        //判断openid是否为空，如果为空表示登录失败
        if (openid == null) {
            throw new LoginFailedException(MessageConstant.LOGIN_FAILED);
        }

        //判断当前用户是否为新用户
        User user = userMapper.getByOpenId(openid);

        //如果为新用户，自动完成注册；新用户默认正常状态
        if(user == null){
            user = User.builder()
                    .openid(openid)
                    .createTime(LocalDateTime.now())
                    .status(User.NORMAL)
                    .build();
            userMapper.insert(user);
        }

        //登录也走同一套用户状态缓存；黑名单用户不能重新登录
        userStatusCacheService.checkStatus(user.getId());
        return user;
    }

    /**
     * C 端 JWT 拦截器使用的状态校验：每次请求都查 MySQL，保证拉黑即时生效。
     *
     * @param userId 用户 id
     */
    @Override
    public void checkStatus(Long userId) {
        // 委托给缓存服务：缓存命中不查库，未命中/Redis异常时回退 MySQL
        userStatusCacheService.checkStatus(userId);
    }

    /**
     * B 端用户分页查询；返回 VO，不带 openid、身份证号等敏感字段。
     *
     * @param query 筛选和分页参数
     * @return 分页结果
     */
    @Override
    public PageResult pageQuery(UserPageQueryDTO query) {
        if (query == null) {
            throw new BaseException("查询条件不能为空");
        }
        if (query.getStatus() != null
                && !User.NORMAL.equals(query.getStatus())
                && !User.BLACKLISTED.equals(query.getStatus())) {
            throw new BaseException(MessageConstant.USER_STATUS_INVALID);
        }

        PageHelper.startPage(query.getPage(), query.getPageSize());
        Page<User> page = (Page<User>) userMapper.pageQuery(query);
        List<UserVO> records = page.getResult().stream()
                .map(this::toUserVO)
                .collect(Collectors.toList());
        return new PageResult(page.getTotal(), records);
    }

    /**
     * 拉黑用户：正常状态才能拉黑，记录原因、时间和操作员工。
     *
     * @param id     用户 id
     * @param reason 拉黑原因
     */
    @Override
    @Transactional
    public void blacklist(Long id, String reason) {
        checkAdmin();
        validateUserId(id);
        String trimmedReason = reason == null ? null : reason.trim();
        if (trimmedReason == null || trimmedReason.isEmpty()) {
            throw new BaseException(MessageConstant.BLACKLIST_REASON_REQUIRED);
        }
        if (trimmedReason.length() > 255) {
            throw new BaseException(MessageConstant.BLACKLIST_REASON_TOO_LONG);
        }

        User user = userMapper.getById(id);
        if (user == null) {
            throw new UserNotFoundException(MessageConstant.USER_NOT_FOUND);
        }
        if (User.BLACKLISTED.equals(user.getStatus())) {
            throw new BaseException(MessageConstant.USER_ALREADY_BLACKLISTED);
        }

        int affected = userMapper.updateBlacklist(id, trimmedReason, BaseContext.getCurrentId());
        if (affected == 0) {
            // 并发下可能已被其他管理员拉黑，按重复操作处理
            throw new BaseException(MessageConstant.USER_ALREADY_BLACKLISTED);
        }
        // 数据库提交后再更新 Redis；更新失败由缓存服务标记强制回源
        userStatusCacheService.updateAfterCommit(id, User.BLACKLISTED);
    }

    /**
     * 解除拉黑：只有已拉黑用户才能解封，并清空拉黑信息。
     *
     * @param id 用户 id
     */
    @Override
    @Transactional
    public void unblacklist(Long id) {
        checkAdmin();
        validateUserId(id);
        User user = userMapper.getById(id);
        if (user == null) {
            throw new UserNotFoundException(MessageConstant.USER_NOT_FOUND);
        }
        if (!User.BLACKLISTED.equals(user.getStatus())) {
            throw new BaseException(MessageConstant.USER_NOT_BLACKLISTED);
        }

        int affected = userMapper.updateUnblacklist(id);
        if (affected == 0) {
            // 并发下可能已被其他管理员解封
            throw new BaseException(MessageConstant.USER_NOT_BLACKLISTED);
        }
        // 数据库提交后再更新 Redis；更新失败由缓存服务标记强制回源
        userStatusCacheService.updateAfterCommit(id, User.NORMAL);
    }

    /**
     * 校验当前登录员工是否为管理员。
     * 管理员标识只从 JWT 中的 empId 查数据库，不接受任何请求参数。
     */
    private void checkAdmin() {
        Long empId = BaseContext.getCurrentId();
        if (empId == null) {
            throw new BaseException(MessageConstant.NO_PERMISSION);
        }
        Integer adminFlag = employeeMapper.getAdminFlagById(empId);
        if (!Integer.valueOf(1).equals(adminFlag)) {
            throw new BaseException(MessageConstant.NO_PERMISSION);
        }
    }

    private void validateUserId(Long id) {
        if (id == null || id <= 0) {
            throw new BaseException(MessageConstant.USER_ID_INVALID);
        }
    }

    private UserVO toUserVO(User user) {
        return UserVO.builder()
                .id(user.getId())
                .name(user.getName())
                .phone(user.getPhone())
                .status(user.getStatus())
                .createTime(user.getCreateTime())
                .blacklistReason(user.getBlacklistReason())
                .blacklistTime(user.getBlacklistTime())
                .operatorId(user.getOperatorId())
                .build();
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
