package com.gnilc.fission.content.support;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.content.entity.dto.AboutUsVariantDto;
import com.gnilc.fission.content.entity.dto.ContentVariantDto;
import com.gnilc.fission.content.entity.enums.ContentLocale;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.List;

/** Enforces completeness and uniqueness of localized editorial variants. */
@Component
public class ContentVariantValidator {
    private static final int TITLE_MAX_LENGTH = 255;

    private final ContentBodyHtmlProcessor bodyHtmlProcessor;
    private final I18nMessageService i18nMessageService;

    public ContentVariantValidator(
            ContentBodyHtmlProcessor bodyHtmlProcessor,
            I18nMessageService i18nMessageService) {
        this.bodyHtmlProcessor = bodyHtmlProcessor;
        this.i18nMessageService = i18nMessageService;
    }

    public void validate(List<ContentVariantDto> variants) {
        Preconditions.checkArgument(variants != null && !variants.isEmpty(),
                i18nMessageService.get("system.content.variant.required"));
        EnumSet<ContentLocale> locales = EnumSet.noneOf(ContentLocale.class);
        for (ContentVariantDto variant : variants) {
            Preconditions.checkArgument(variant != null && variant.getLocale() != null,
                    i18nMessageService.get("system.content.locale.required"));
            Preconditions.checkArgument(locales.add(variant.getLocale()),
                    i18nMessageService.get("system.content.locale.duplicate"));
            Preconditions.checkArgument(StringUtils.isNotBlank(variant.getTitle()),
                    i18nMessageService.get("system.content.title.required"));
            Preconditions.checkArgument(
                    variant.getTitle().codePointCount(0, variant.getTitle().length()) <= TITLE_MAX_LENGTH,
                    i18nMessageService.get("system.content.title.tooLong"));
            bodyHtmlProcessor.validate(variant.getBody());
        }
        Preconditions.checkArgument(locales.contains(ContentLocale.ENGLISH),
                i18nMessageService.get("system.content.english.required"));
    }

    public void validateBodies(List<AboutUsVariantDto> variants) {
        Preconditions.checkArgument(variants != null && !variants.isEmpty(),
                i18nMessageService.get("system.content.variant.required"));
        EnumSet<ContentLocale> locales = EnumSet.noneOf(ContentLocale.class);
        for (AboutUsVariantDto variant : variants) {
            Preconditions.checkArgument(variant != null && variant.getLocale() != null,
                    i18nMessageService.get("system.content.locale.required"));
            Preconditions.checkArgument(locales.add(variant.getLocale()),
                    i18nMessageService.get("system.content.locale.duplicate"));
            bodyHtmlProcessor.validate(variant.getBody());
        }
        Preconditions.checkArgument(locales.contains(ContentLocale.ENGLISH),
                i18nMessageService.get("system.content.english.required"));
    }
}
