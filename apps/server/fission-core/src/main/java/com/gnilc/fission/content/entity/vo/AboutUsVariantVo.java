package com.gnilc.fission.content.entity.vo;

import com.gnilc.fission.content.entity.enums.ContentLocale;
import lombok.Data;

/** 后台关于我们内容的一种已编写语言版本。 */
@Data
public class AboutUsVariantVo {
    /** 内容语言代码，取 en-US、ha-NG 或 yo-NG；未提供请求语言版本时回退英语。 */
    private ContentLocale locale;
    /** 后台编辑使用的 HTML 展示副本，保留 data-object-key 并为托管图片派生 src；存储原文不变。 */
    private String body;
}
