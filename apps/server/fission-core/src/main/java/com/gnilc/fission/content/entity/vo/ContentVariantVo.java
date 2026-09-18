package com.gnilc.fission.content.entity.vo;

import com.gnilc.fission.content.entity.enums.ContentLocale;
import lombok.Data;

/** 后台新闻或公告的一种已编写语言内容。 */
@Data
public class ContentVariantVo {
    /** 内容语言代码，取 en-US、ha-NG 或 yo-NG；未提供请求语言版本时回退英语。 */
    private ContentLocale locale;
    /** 当前语言的内容标题。 */
    private String title;
    /** 用于展示的富文本 HTML，托管图片已按对象键补充可访问的 src。 */
    private String body;
}
