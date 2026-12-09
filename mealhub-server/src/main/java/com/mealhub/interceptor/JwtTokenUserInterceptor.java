package com.mealhub.interceptor;

import com.alibaba.fastjson.JSON;
import com.mealhub.constant.JwtClaimsConstant;
import com.mealhub.constant.MessageConstant;
import com.mealhub.context.BaseContext;
import com.mealhub.exception.UserBlacklistedException;
import com.mealhub.exception.UserNotFoundException;
import com.mealhub.properties.JwtProperties;
import com.mealhub.result.Result;
import com.mealhub.service.UserService;
import com.mealhub.utils.JwtUtil;
import io.jsonwebtoken.Claims;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * C 端 JWT 校验拦截器。
 *
 * <p>在原有 JWT 校验之后增加用户状态检查：每次请求都查 MySQL，
 * 因此已登录用户被拉黑后，旧 JWT 的下一次请求立即被拒绝。</p>
 */
@Component
@Slf4j
public class JwtTokenUserInterceptor implements HandlerInterceptor {

    @Autowired
    private JwtProperties jwtProperties;
    @Autowired
    private UserService userService;

    /**
     * 校验 JWT 并检查用户状态。
     *
     * @param request  请求
     * @param response 响应
     * @param handler  处理器
     * @return true 放行；false 拒绝
     * @throws Exception 写响应失败时抛出
     */
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        //判断当前拦截到的是Controller的方法还是其他资源
        if (!(handler instanceof HandlerMethod)) {
            //当前拦截到的不是动态方法，直接放行
            return true;
        }

        //1、从请求头中获取令牌
        String token = request.getHeader(jwtProperties.getUserTokenName());

        //2、校验令牌
        try {
            log.info("校验用户端 JWT");
            Claims claims = JwtUtil.parseJWT(jwtProperties.getUserSecretKey(), token);
            Long userId = Long.valueOf(claims.get(JwtClaimsConstant.USER_ID).toString());
            log.info("当前用户的id：{}", userId);

            // 3、查 MySQL 校验状态：用户不存在或已拉黑都不能放行
            userService.checkStatus(userId);
            BaseContext.setCurrentId(userId);
            return true;
        } catch (UserBlacklistedException ex) {
            log.warn("用户已被拉黑，拒绝请求：{}", ex.getMessage());
            writeError(response, HttpServletResponse.SC_FORBIDDEN, ex.getMessage());
            return false;
        } catch (UserNotFoundException ex) {
            log.warn("用户不存在，拒绝请求：{}", ex.getMessage());
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, ex.getMessage());
            return false;
        } catch (Exception ex) {
            // JWT 解析失败、过期、签名错误等
            log.error("jwt校验失败: {}", ex.getClass().getSimpleName(), ex);
            writeError(response, HttpServletResponse.SC_UNAUTHORIZED, MessageConstant.USER_NOT_LOGIN);
            return false;
        }
    }

    /**
     * 输出统一 Result 结构的错误响应。
     *
     * @param response 响应
     * @param status   HTTP 状态码
     * @param message  错误信息
     * @throws IOException 写响应失败
     */
    private void writeError(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(JSON.toJSONString(Result.error(message)));
    }

    public void afterCompletion(HttpServletRequest request,
                                HttpServletResponse response,
                                Object handler, Exception ex){
        BaseContext.removeCurrentId();
    }
}
