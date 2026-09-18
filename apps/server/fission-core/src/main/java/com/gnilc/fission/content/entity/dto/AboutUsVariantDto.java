package com.gnilc.fission.content.entity.dto;

import com.gnilc.fission.content.entity.enums.ContentLocale;
import lombok.Data;

/** 关于我们内容的一种语言正文输入。 */
@Data
public class AboutUsVariantDto {
    /** 必填的内容语言；同组语言不得重复，整组必须包含英语 en-US。 */
    private ContentLocale locale;
    /** 非空的合法富文本 HTML，须含可见文字或托管图片；图片仅使用 data-object-key 引用已就绪图片，不接收 src。 */
    private String body;
}
