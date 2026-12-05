package com.mealhub.controller.admin;

import com.mealhub.constant.MessageConstant;
import com.mealhub.exception.BaseException;
import com.mealhub.result.Result;
import com.mealhub.utils.AliOssUtil;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/admin/common")
@Api(tags = "通用接口")
@Slf4j
public class CommonController {

    //与接口文档约定一致：仅允许上传图片，防止 OSS 桶被当作任意文件存储
    private static final Set<String> ALLOWED_EXTENSIONS =
            Set.of(".jpg", ".jpeg", ".png", ".gif", ".bmp", ".webp");

    @Autowired
    private AliOssUtil aliOssUtil;

    @PostMapping("/upload")
    @ApiOperation("文件上传")
    public Result<String> upload(MultipartFile file) {
        log.info("文件上传：{}", file);

        //前端约定"图片不超过2M"，空文件或缺少文件名/扩展名均属非法输入，先挡掉
        if (file == null || file.isEmpty()) {
            throw new BaseException(MessageConstant.UPLOAD_FILE_EMPTY);
        }
        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null || originalFilename.lastIndexOf('.') < 0) {
            throw new BaseException(MessageConstant.UPLOAD_FILE_TYPE_ERROR);
        }
        String extension = originalFilename.substring(originalFilename.lastIndexOf('.')).toLowerCase(Locale.ROOT);
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new BaseException(MessageConstant.UPLOAD_FILE_TYPE_ERROR);
        }

        try {
            //用UUID重命名，避免中文文件名和重名覆盖
            String objectName = UUID.randomUUID().toString() + extension;

            String url = aliOssUtil.upload(file.getBytes(), objectName);
            if (url == null) {
                throw new BaseException(MessageConstant.UPLOAD_FAILED);
            }
            return Result.success(url);
        } catch (IOException e) {
            log.error("文件上传失败：{}", e.getMessage());
            throw new BaseException(MessageConstant.UPLOAD_FAILED);
        }
    }
}