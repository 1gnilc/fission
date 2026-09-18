package com.gnilc.fission.s3;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;
import java.time.Duration;

/** 对象存储及托管图片清理配置；由应用启动校验必填项和范围。 */
@Setter
@Getter
@ConfigurationProperties(prefix = "app.s3")
public class S3Properties {
    /** 平台允许的图片大小上限，单位为字节，即 3 MiB。 */
    public static final long MAX_IMAGE_FILE_SIZE = 3_145_728L;

    /** 对象存储访问端点，必须配置。 */
    private URI endpoint;
    /** 用于签名的存储区域，默认 {@code auto}。 */
    private String region = "auto";
    /** 保存托管图片的存储桶名称，必须配置。 */
    private String bucket;
    /** 对象存储访问凭证的标识，必须配置。 */
    private String accessKey;
    /** 对象存储访问凭证的密钥，必须配置并按敏感配置管理。 */
    private String secretKey;
    /** 用于生成图片展示地址的公开基础 URL，必须配置。 */
    private String publicBaseUrl;
    /** 上传签名有效时长，默认 10 分钟，必须为正。 */
    private Duration presignExpiry = Duration.ofMinutes(10);
    /** 未确认上传对象的保留时长，默认 24 小时，必须为正。 */
    private Duration pendingRetention = Duration.ofHours(24);
    /** 清理任务的 Cron 表达式，默认每天 03:00 执行。 */
    private String cleanupCron = "0 0 3 * * *";
    /** 解释清理任务时间的时区，默认 UTC。 */
    private String cleanupZone = "UTC";
    /** 允许上传的文件大小，单位为字节；必须为正且不超过 3 MiB。 */
    private long maxFileSize = MAX_IMAGE_FILE_SIZE;

    public void validate() {
        require(endpoint != null, "S3 endpoint must be configured.");
        requireNotBlank(region, "S3 region must be configured.");
        requireNotBlank(bucket, "S3 bucket must be configured.");
        requireNotBlank(accessKey, "S3 access key must be configured.");
        requireNotBlank(secretKey, "S3 secret key must be configured.");
        requireNotBlank(publicBaseUrl, "S3 public base URL must be configured.");
        require(presignExpiry != null && !presignExpiry.isNegative() && !presignExpiry.isZero(),
                "S3 presign expiry must be positive.");
        require(pendingRetention != null && !pendingRetention.isNegative() && !pendingRetention.isZero(),
                "S3 pending retention must be positive.");
        requireNotBlank(cleanupCron, "S3 cleanup cron must be configured.");
        requireNotBlank(cleanupZone, "S3 cleanup zone must be configured.");
        require(maxFileSize > 0, "S3 maximum file size must be positive.");
        require(maxFileSize <= MAX_IMAGE_FILE_SIZE,
                "S3 maximum file size must not exceed 3 MiB.");
    }

    private static void require(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException(message);
        }
    }

    private static void requireNotBlank(String value, String message) {
        require(value != null && !value.isBlank(), message);
    }

}
