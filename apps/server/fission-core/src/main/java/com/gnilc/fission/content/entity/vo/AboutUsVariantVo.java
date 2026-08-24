package com.gnilc.fission.content.entity.vo;

import com.gnilc.fission.content.entity.enums.ContentLocale;
import lombok.Data;

@Data
public class AboutUsVariantVo {
    private ContentLocale locale;
    private String body;
}
