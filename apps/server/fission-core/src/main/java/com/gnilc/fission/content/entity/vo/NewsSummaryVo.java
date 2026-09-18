package com.gnilc.fission.content.entity.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.gnilc.fission.image.annotation.ObjectKeyToUrl;
import lombok.Data;

import java.time.Instant;

/** 客户侧已启用新闻的当前语言列表摘要。 */
@Data
public class NewsSummaryVo {
    /** 记录主键。 */
    private Long id;
    /** 内部用于派生封面地址的托管图片对象键，不序列化到 JSON。 */
    @JsonIgnore
    private String coverImageObjectKey;
    /** 由封面图片对象键派生的可访问地址。 */
    @ObjectKeyToUrl("coverImageObjectKey")
    private String coverImageUrl;
    /** 当前语言的内容标题。 */
    private String title;
    /** 新闻发布时间，使用 UTC 时间点。 */
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant publicationTime;
    /** 新闻累计浏览次数，可由管理员指定非负值。 */
    private Long viewCount;
}
