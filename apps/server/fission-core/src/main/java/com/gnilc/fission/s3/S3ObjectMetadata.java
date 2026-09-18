package com.gnilc.fission.s3;

import lombok.AllArgsConstructor;
import lombok.Data;

/** 对象存储返回的文件元数据，用于确认上传内容。 */
@Data
@AllArgsConstructor
public class S3ObjectMetadata {
    /** 对象存储记录的文件 MIME 类型。 */
    private final String contentType;
    /** 对象存储记录的文件长度，单位为字节。 */
    private final long contentLength;
}
