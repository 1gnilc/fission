package com.gnilc.fission.content.entity.bo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.gnilc.fission.content.entity.enums.ContentLocale;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/** Persisted localized body of the singleton About Us Content. */
@Data
@TableName("nv_about_us_variant")
public class AboutUsVariantBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;
    private ContentLocale locale;
    private String body;
}
