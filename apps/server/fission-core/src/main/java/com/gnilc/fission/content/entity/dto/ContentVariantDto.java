package com.gnilc.fission.content.entity.dto;

import com.gnilc.fission.content.entity.enums.ContentLocale;
import lombok.Data;

/** 新闻或公告的一种语言标题与正文输入。 */
@Data
public class ContentVariantDto {
    /** 必填的内容语言；同组语言不得重复，整组必须包含英语 en-US。 */
    private ContentLocale locale;
    /** 必填且非空白的本语言标题，至多 255 个字符。 */
    private String title;
    /** 非空的合法富文本 HTML，须含可见文字或托管图片；图片仅使用 data-object-key 引用已就绪图片，不接收 src。 */
    private String body;
}
