package com.gnilc.fission.content.entity.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.gnilc.fission.image.annotation.ObjectKeyToUrl;
import lombok.Data;

import java.time.Instant;
import java.util.List;

/** 后台新闻详情，包含全部已编写语言内容。 */
@Data
public class NewsVo {
    /** 记录主键。 */
    private Long id;
    /** 记录创建时间，使用 UTC 时间点。 */
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant createTime;
    /** 记录最近更新时间，使用 UTC 时间点；尚未更新时可为空。 */
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant updateTime;
    /** 新闻封面的托管图片对象键。 */
    private String coverImageObjectKey;
    /** 由封面图片对象键派生的可访问地址。 */
    @ObjectKeyToUrl("coverImageObjectKey")
    private String coverImageUrl;
    /** 新闻发布时间，使用 UTC 时间点。 */
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant publicationTime;
    /** 新闻累计浏览次数，可由管理员指定非负值。 */
    private Long viewCount;
    /** 是否启用；仅启用内容可进入客户侧可见内容集合。 */
    private Boolean enabled;
    /** 已编写的各语言内容版本，英语版本必需，每种语言最多一项。 */
    private List<ContentVariantVo> variants;
}
