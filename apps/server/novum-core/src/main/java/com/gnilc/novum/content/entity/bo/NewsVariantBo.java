package com.gnilc.novum.content.entity.bo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.gnilc.novum.content.entity.enums.ContentLocale;
import lombok.Data;

@Data
@TableName("nv_news_variant")
public class NewsVariantBo {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long newsId;
    private ContentLocale locale;
    private String title;
    private String body;
}
