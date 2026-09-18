package com.gnilc.fission.content.entity.bo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.gnilc.fission.content.entity.enums.ContentLocale;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** 关于我们单例内容的一个语言正文记录，无独立创建、更新或删除生命周期。 */
@Data
@TableName("nv_about_us_variant")
public class AboutUsVariantBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 记录主键。 */
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 内容语言代码，取 en-US、ha-NG 或 yo-NG；未提供请求语言版本时回退英语。 */
    private ContentLocale locale;
    /** 按校验通过的原文存储的富文本 HTML；图片以 data-object-key 保存稳定身份，不存储展示 src。 */
    private String body;
}
