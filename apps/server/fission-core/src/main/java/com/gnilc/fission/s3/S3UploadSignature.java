package com.gnilc.fission.s3;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.net.URI;
import java.time.Instant;
import java.util.Map;

/** 客户端直传对象所需的签名地址、请求头和过期时间。 */
@Data
@AllArgsConstructor
public class S3UploadSignature {
    /** 客户端上传文件使用的临时签名 URL。 */
    private final URI uploadUrl;
    /** 直传请求必须携带的签名请求头。 */
    private final Map<String, String> headers;
    /** 签名失效的 UTC 时间点。 */
    private final Instant expiresAt;
}
