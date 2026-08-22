package com.gnilc.novum.content.entity.vo;

import com.gnilc.novum.content.entity.enums.ContentLocale;
import lombok.Data;

@Data
public class AboutUsVariantVo {
    private ContentLocale locale;
    private String body;
}
