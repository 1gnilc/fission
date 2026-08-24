package com.gnilc.fission.content.entity.vo;

import com.gnilc.fission.content.entity.enums.ContentLocale;
import lombok.Data;

/** Localized editorial content returned to Content administration. */
@Data
public class ContentVariantVo {
    private ContentLocale locale;
    private String title;
    private String body;
}
