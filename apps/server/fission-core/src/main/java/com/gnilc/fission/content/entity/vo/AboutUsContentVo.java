package com.gnilc.fission.content.entity.vo;

import lombok.Data;

/** 按请求语言解析并回退后的关于我们正文。 */
@Data
public class AboutUsContentVo {
    /** 用于展示的富文本 HTML，托管图片已按对象键补充可访问的 src。 */
    private String body;
}
