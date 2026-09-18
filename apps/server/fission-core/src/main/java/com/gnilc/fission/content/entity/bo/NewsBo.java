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

/** 新闻封面、发布时间、浏览量及启用状态的持久化记录。 */
@Data
@TableName("nv_news")
public class NewsBo implements Serializable {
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
    /** 新闻封面的托管图片对象键。 */
    private String coverImageObjectKey;
    /** 新闻发布时间，使用 UTC 时间点。 */
    private Instant publicationTime;
    /** 新闻累计浏览次数，可由管理员指定非负值。 */
    private Long viewCount;
    /** 是否启用；仅启用内容可进入客户侧可见内容集合。 */
    private Boolean enabled;
}
