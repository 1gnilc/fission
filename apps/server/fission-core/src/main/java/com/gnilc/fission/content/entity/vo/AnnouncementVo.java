package com.gnilc.fission.content.entity.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.gnilc.fission.content.entity.enums.AnnouncementScope;
import lombok.Data;

import java.time.Instant;
import java.util.List;

/** 后台公告列表项，包含全部语言版本及明确收件人数。 */
@Data
public class AnnouncementVo {
    /** 记录主键。 */
    private Long id;
    /** 记录创建时间，使用 UTC 时间点。 */
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant createTime;
    /** 记录最近更新时间，使用 UTC 时间点；尚未更新时可为空。 */
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant updateTime;
    /** 是否启用；仅启用内容可进入客户侧可见内容集合。 */
    private Boolean enabled;
    /** 公告最近一次启用时的 UTC 时间点；从未启用时为空，不等同于创建或编辑时间。 */
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant publishedAt;
    /** 公告适用范围：全部客户或明确选定的客户集合。 */
    private AnnouncementScope scope;
    /** 明确指定的收件人数量；面向全部客户的公告为零，不是全部客户人数。 */
    private Integer recipientCount;
    /** 已编写的各语言内容版本，英语版本必需，每种语言最多一项。 */
    private List<ContentVariantVo> variants;
}
