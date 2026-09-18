package com.gnilc.fission.image.entity.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.Instant;
import java.util.Map;

/** 图片直接上传所需的签名地址、请求信息与签名到期时间。 */
@Data
public class ImagePresignVo {
    /** 图片在 S3 中的稳定对象键。 */
    private String objectKey;
    /** 用于直传图片的限时签名 URL。 */
    private String uploadUrl;
    /** 直传签名要求的 HTTP 方法，当前为 PUT。 */
    private String method;
    /** 直传请求必须附带的签名相关请求头。 */
    private Map<String, String> headers;
    /** 当前直传签名失效的 UTC 时间点，不是待上传记录的清理截止时间。 */
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant expiresAt;
}
