package com.mealhub.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.nio.charset.StandardCharsets;

@Component
@ConfigurationProperties(prefix = "mealhub.jwt")
@Data
public class JwtProperties {

    /**
     * 管理端员工生成jwt令牌相关配置
     */
    private String adminSecretKey;
    private long adminTtl;
    private String adminTokenName;

    /**
     * 用户端微信用户生成jwt令牌相关配置
     */
    private String userSecretKey;
    private long userTtl;
    private String userTokenName;

    /**
     * 启动时校验 JWT 密钥。JwtUtil 使用 HS256，按 RFC 7518 要求密钥至少 256 bit（32 字节）。
     */
    @PostConstruct
    public void validateSecretKeys() {
        validateSecretKey("管理端", "MEALHUB_JWT_ADMIN_SECRET_KEY", adminSecretKey);
        validateSecretKey("用户端", "MEALHUB_JWT_USER_SECRET_KEY", userSecretKey);
    }

    private void validateSecretKey(String client, String envName, String secretKey) {
        if (secretKey == null || secretKey.trim().isEmpty()) {
            throw new IllegalStateException(client + " JWT 密钥未配置，请设置环境变量 " + envName
                    + "（HS256 要求至少 32 字节）");
        }
        int keyLength = secretKey.getBytes(StandardCharsets.UTF_8).length;
        if (keyLength < 32) {
            throw new IllegalStateException(client + " JWT 密钥长度不足：" + envName
                    + " 当前 " + keyLength + " 字节，HS256 要求至少 32 字节");
        }
    }

}
