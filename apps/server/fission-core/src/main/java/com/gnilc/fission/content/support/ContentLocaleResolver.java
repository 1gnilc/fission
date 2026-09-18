package com.gnilc.fission.content.support;

import com.gnilc.fission.content.entity.enums.ContentLocale;
import com.gnilc.fission.content.entity.vo.ContentVariantVo;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;

/** 按请求语言选择完整内容版本；缺少该版本时统一回退英语，不混拼不同语言字段。 */
@Component
public class ContentLocaleResolver {
    /** 返回首选语言完整版本；首选缺失时必须有英语回退，否则按存储契约破坏直接失败。 */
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

    /** 仅识别已支持的豪萨语和约鲁巴语地区代码，其他请求语言统一使用英语。 */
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
