package com.gnilc.fission.image.entity.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.gnilc.fission.image.entity.enums.ImageStatus;
import lombok.Data;

import java.time.Instant;

/** 已确认托管图片的存储身份、元数据和展示地址。 */
@Data
public class ImageVo {
    /** 记录主键。 */
    private Long id;
    /** 图片在 S3 中的稳定对象键。 */
    private String objectKey;
    /** 图片对象键派生的可访问地址。 */
    private String url;
    /** 上传声明的媒体类型，完成上传时须与对象元数据匹配。 */
    private String contentType;
    /** 上传声明的文件大小，单位为字节，完成上传时须与对象实际大小一致。 */
    private Long contentLength;
    /** 图片上传生命周期状态，确认上传和图片库查询的正常输出为 READY。 */
    private ImageStatus status;
    /** 记录创建时间，使用 UTC 时间点。 */
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant createTime;
}
