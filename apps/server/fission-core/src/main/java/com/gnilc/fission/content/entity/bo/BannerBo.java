package com.gnilc.fission.content.entity.bo;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;

/** 轮播图片、顺序及启用状态的持久化记录。 */
@Data
@TableName("nv_banner")
public class BannerBo implements Serializable {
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
    /** 托管图片的稳定对象键，业务记录不存储展示 URL。 */
    private String imageObjectKey;
    /** 轮播展示顺序，数值越小越靠前，同值按主键排序。 */
    private Integer sort;
    /** 是否启用；仅启用内容可进入客户侧可见内容集合。 */
    private Boolean enabled;
}
