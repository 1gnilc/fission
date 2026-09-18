package com.gnilc.fission.image.entity.bo;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.gnilc.fission.image.entity.enums.ImageStatus;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;

/** 托管图片的稳定存储标识、上传元数据和生命周期记录。 */
@Data
@TableName("sys_image")
public class ImageBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 记录主键。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 逻辑删除标记：0 表示有效，1 表示已删除。 */
    private Integer del;

    /** 记录创建时间，使用 UTC 时间点。 */
    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;

    /** 记录最近更新时间，使用 UTC 时间点；尚未更新时可为空。 */
    @TableField(fill = FieldFill.UPDATE)
    private Instant updateTime;

    /** 图片在 S3 中的稳定对象键。 */
    private String objectKey;

    /** 上传声明的媒体类型，完成上传时须与对象元数据匹配。 */
    private String contentType;

    /** 上传声明的文件大小，单位为字节，完成上传时须与对象实际大小一致。 */
    private Long contentLength;

    /** 上传生命周期状态：PENDING 等待上传确认，READY 已确认可供业务引用。 */
    private ImageStatus status;

    /** 待确认上传记录的 UTC 过期时间；确认完成后清空，与上传签名本身的到期时间不同。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Instant expiresAt;
}
