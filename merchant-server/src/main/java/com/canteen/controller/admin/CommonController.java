package com.canteen.controller.admin;

import com.aliyuncs.exceptions.ClientException;
import com.canteen.result.Result;
import com.canteen.utils.AliOssUtil;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/admin/common")
@Api(tags = "通用配置")
@Slf4j
public class CommonController {

    private static final Set<String> IMAGE_EXTENSIONS = new HashSet<>(
            Arrays.asList("jpg", "jpeg", "png", "gif", "webp"));
    private static final long MAX_FILE_SIZE = 5 * 1024 * 1024;

    @Autowired
    private AliOssUtil aliOssUtil;
    /**
     * 文件上传
     * @return
     */
    @PostMapping("/upload")
    @ApiOperation("文件上传")
    public Result<String> upload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return Result.error("上传文件不能为空");
        }
        log.info("文件上传: {}", file.getOriginalFilename());
        if (file.getSize() > MAX_FILE_SIZE) {
            return Result.error("文件大小不能超过5MB");
        }
        //原始文件名可能没有后缀，先判断点的位置再截取
        String originalFilename = file.getOriginalFilename();
        int dotIndex = originalFilename == null ? -1 : originalFilename.lastIndexOf(".");
        if (dotIndex < 0 || dotIndex == originalFilename.length() - 1) {
            return Result.error("文件名缺少有效后缀");
        }
        String extension = originalFilename.substring(dotIndex + 1).toLowerCase();
        if (!IMAGE_EXTENSIONS.contains(extension)) {
            return Result.error("仅支持jpg/jpeg/png/gif/webp格式的图片");
        }
        try {
            //构造新文件名
            String objectName = UUID.randomUUID().toString() + "." + extension;
            //文件的请求路径
            String filePath = aliOssUtil.upload(file.getBytes(), objectName);
            return Result.success(filePath);

        } catch (IOException e) {
            log.error("文件上传失败IO异常", e);
        } catch (ClientException e) {
            log.error("文件上传失败阿里云异常", e);
        }
        return Result.error("文件上传失败");
    }
}
