package com.gnilc.fission.content.entity.bo;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.gnilc.fission.content.entity.enums.AnnouncementScope;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;

/** 公告启用状态、受众范围及最近发布时间的持久化记录。 */
@Data
@TableName("nv_announcement")
public class AnnouncementBo implements Serializable {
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
    /** 是否启用；仅启用内容可进入客户侧可见内容集合。 */
    private Boolean enabled;
    /** 公告最近一次启用时的 UTC 时间点；从未启用时为空，不等同于创建或编辑时间。 */
    private Instant publishedAt;
    /** 公告适用范围：全部客户或明确选定的客户集合。 */
    private AnnouncementScope scope;
}
