package com.gnilc.fission.s3;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.Duration;

/** 生成对象直传签名所需的对象身份、内容约束与有效时长。 */
@Data
@AllArgsConstructor
public class S3UploadRequest {
    /** 对象在存储桶内的稳定键，不是公开访问 URL。 */
    private final String objectKey;
    /** 上传时要求使用的文件 MIME 类型。 */
    private final String contentType;
    /** 声明的上传文件长度，单位为字节。 */
    private final long contentLength;
    /** 本次上传签名的有效时长。 */
    private final Duration expiry;
}
