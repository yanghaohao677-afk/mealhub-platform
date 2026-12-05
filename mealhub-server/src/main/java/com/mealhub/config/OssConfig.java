package com.mealhub.config;

import com.mealhub.properties.AliOssProperties;
import com.mealhub.utils.AliOssUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 配置类，注册web层相关组件
 */
@Configuration
@Slf4j
public class OssConfig {

    private final AliOssProperties aliOssProperties;

    public OssConfig(AliOssProperties aliOssProperties) {
        this.aliOssProperties = aliOssProperties;
    }

    @Bean
    public AliOssUtil aliOssUtil() {
        log.info("开始创建阿里云文件上传工具类对象：{}", aliOssProperties);
        return new AliOssUtil(
                aliOssProperties.getEndpoint(),
                aliOssProperties.getAccessKeyId(),
                aliOssProperties.getAccessKeySecret(),
                aliOssProperties.getBucketName());
    }
}