package com.gnilc.fission.content.support;

import com.gnilc.fission.content.entity.enums.ContentLocale;
import com.gnilc.fission.content.entity.vo.ContentVariantVo;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;

/** Selects a complete public editorial variant with deterministic English fallback. */
@Component
public class ContentLocaleResolver {
    public ContentVariantVo resolve(Locale requestLocale, List<ContentVariantVo> variants) {
        ContentLocale preferred = resolveLocale(requestLocale);
        return variants.stream()
                .filter(variant -> variant.getLocale() == preferred)
                .findFirst()
                .orElseGet(() -> variants.stream()
                        .filter(variant -> variant.getLocale() == ContentLocale.ENGLISH)
                        .findFirst()
                        .orElseThrow());
    }

    public ContentLocale resolveLocale(Locale locale) {
        if (locale != null && "ha-NG".equalsIgnoreCase(locale.toLanguageTag())) {
            return ContentLocale.HAUSA;
        }
        if (locale != null && "yo-NG".equalsIgnoreCase(locale.toLanguageTag())) {
            return ContentLocale.YORUBA;
        }
        return ContentLocale.ENGLISH;
    }
}
