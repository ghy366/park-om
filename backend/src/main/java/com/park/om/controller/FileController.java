package com.park.om.controller;

import com.park.om.common.Result;
import com.park.om.common.annotation.OpLog;
import com.park.om.service.FileUploadService;
import com.park.om.vo.UploadVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 文件上传接口
 */
@Tag(name = "文件上传", description = "工单报修 / 维修图片上传")
@RestController
@RequestMapping("/files")
@RequiredArgsConstructor
public class FileController {

    private final FileUploadService fileUploadService;

    @Operation(summary = "上传图片（jpg/png/gif/webp，最大 5MB）")
    @PostMapping("/upload")
    @PreAuthorize("isAuthenticated()")
    @OpLog(module = "文件管理", operation = "上传图片")
    public Result<UploadVO> upload(@RequestParam("file") MultipartFile file) {
        return Result.success(fileUploadService.upload(file));
    }
}
