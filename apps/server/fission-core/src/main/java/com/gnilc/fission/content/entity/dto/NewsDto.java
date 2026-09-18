package com.gnilc.fission.content.entity.dto;

import lombok.Data;

import java.time.Instant;
import java.util.List;

/** 新闻封面、发布时间及全部语言内容的保存输入。 */
@Data
public class NewsDto {
    /** 必填且已经完成上传的新闻封面对象键。 */
    private String coverImageObjectKey;
    /** 必填的新闻发布时间，使用 UTC 时间点。 */
    private Instant publicationTime;
    /** 已编写的各语言内容版本，英语版本必需，每种语言最多一项。 */
    private List<ContentVariantDto> variants;
}
