package com.park.om.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 文件上传结果
 * <p>
 * 只返回可访问的相对 URL，不暴露服务器绝对路径。
 */
@Data
public class UploadVO implements Serializable {

    /** 可访问地址，如 /api/files/202611/8f3c....png */
    private String url;

    /** 原始文件名（仅用于展示，不参与存储路径） */
    private String originalName;

    /** 字节数 */
    private long size;

    /** 服务端判定的真实类型 */
    private String contentType;
}
