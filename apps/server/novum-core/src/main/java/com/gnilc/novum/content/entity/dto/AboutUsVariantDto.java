package com.gnilc.novum.content.entity.dto;

import com.gnilc.novum.content.entity.enums.ContentLocale;
import lombok.Data;

@Data
public class AboutUsVariantDto {
    private ContentLocale locale;
    private String body;
}
