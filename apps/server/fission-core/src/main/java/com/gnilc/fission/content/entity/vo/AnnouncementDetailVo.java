package com.gnilc.fission.content.entity.vo;

import lombok.Data;

/** 当前访问者适用且按请求语言解析后的公告展示内容。 */
@Data
public class AnnouncementDetailVo {
    /** 记录主键。 */
    private Long id;
    /** 当前语言的内容标题。 */
    private String title;
    /** 用于展示的富文本 HTML，托管图片已按对象键补充可访问的 src。 */
    private String body;
}
