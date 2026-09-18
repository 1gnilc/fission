package com.gnilc.fission.content.entity.dto;

import com.gnilc.common.utils.PageParams;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.Instant;

/** 后台新闻分页查询的可选筛选条件。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class NewsQueryDto extends PageParams {
    /** 按已有任一语言标题模糊匹配的可选关键词。 */
    private String title;
    /** 精确匹配的启用状态；null 表示不筛选。 */
    private Boolean enabled;
    /** 新闻发布时间的可选 UTC 下界，包含该时刻。 */
    private Instant publicationTimeFrom;
    /** 新闻发布时间的可选 UTC 上界，包含该时刻，不得早于下界。 */
    private Instant publicationTimeTo;
}
