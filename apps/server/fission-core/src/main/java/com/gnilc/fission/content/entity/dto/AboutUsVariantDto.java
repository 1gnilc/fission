package com.gnilc.fission.content.entity.dto;

import com.gnilc.fission.content.entity.enums.ContentLocale;
import lombok.Data;

@Data
public class AboutUsVariantDto {
    private ContentLocale locale;
    private String body;
}
