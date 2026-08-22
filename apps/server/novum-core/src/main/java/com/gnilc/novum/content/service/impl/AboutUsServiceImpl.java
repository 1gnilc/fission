package com.gnilc.novum.content.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.novum.content.entity.bo.AboutUsVariantBo;
import com.gnilc.novum.content.entity.dto.AboutUsDto;
import com.gnilc.novum.content.entity.dto.AboutUsVariantDto;
import com.gnilc.novum.content.entity.enums.ContentLocale;
import com.gnilc.novum.content.entity.vo.AboutUsContentVo;
import com.gnilc.novum.content.entity.vo.AboutUsVariantVo;
import com.gnilc.novum.content.service.AboutUsService;
import com.gnilc.novum.content.service.AboutUsVariantService;
import com.gnilc.novum.content.support.ContentBodyHtmlProcessor;
import com.gnilc.novum.content.support.ContentLocaleResolver;
import com.gnilc.novum.content.support.ContentVariantValidator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
public class AboutUsServiceImpl implements AboutUsService {
    private final AboutUsVariantService aboutUsVariantService;
    private final ContentVariantValidator variantValidator;
    private final ContentLocaleResolver localeResolver;
    private final ContentBodyHtmlProcessor bodyHtmlProcessor;
    private final I18nMessageService i18nMessageService;

    public AboutUsServiceImpl(
            AboutUsVariantService aboutUsVariantService,
            ContentVariantValidator variantValidator,
            ContentLocaleResolver localeResolver,
            ContentBodyHtmlProcessor bodyHtmlProcessor,
            I18nMessageService i18nMessageService) {
        this.aboutUsVariantService = aboutUsVariantService;
        this.variantValidator = variantValidator;
        this.localeResolver = localeResolver;
        this.bodyHtmlProcessor = bodyHtmlProcessor;
        this.i18nMessageService = i18nMessageService;
    }

    @Override
    public List<AboutUsVariantVo> getVariants() {
        return aboutUsVariantService.lambdaQuery()
                .orderByAsc(AboutUsVariantBo::getLocale)
                .list()
                .stream()
                .map(this::toVariantVo)
                .toList();
    }

    @Override
    @Transactional
    public void updateAboutUs(AboutUsDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.content.variant.required"));
        variantValidator.validateBodies(dto.getVariants());
        aboutUsVariantService.remove(Wrappers.<AboutUsVariantBo>lambdaQuery()
                .isNotNull(AboutUsVariantBo::getId));
        aboutUsVariantService.saveBatch(dto.getVariants().stream().map(this::toBo).toList());
    }

    @Override
    public AboutUsContentVo getCurrent(Locale locale) {
        List<AboutUsVariantVo> variants = getVariants();
        if (variants.isEmpty()) {
            return null;
        }
        ContentLocale preferred = localeResolver.resolveLocale(locale);
        AboutUsVariantVo variant = variants.stream()
                .filter(candidate -> candidate.getLocale() == preferred)
                .findFirst()
                .orElseGet(() -> variants.stream()
                        .filter(candidate -> candidate.getLocale() == ContentLocale.ENGLISH)
                        .findFirst()
                        .orElseThrow());
        AboutUsContentVo result = new AboutUsContentVo();
        result.setBody(variant.getBody());
        return result;
    }

    private AboutUsVariantBo toBo(AboutUsVariantDto source) {
        AboutUsVariantBo result = new AboutUsVariantBo();
        result.setLocale(source.getLocale());
        result.setBody(source.getBody());
        return result;
    }

    private AboutUsVariantVo toVariantVo(AboutUsVariantBo source) {
        AboutUsVariantVo result = new AboutUsVariantVo();
        result.setLocale(source.getLocale());
        result.setBody(bodyHtmlProcessor.present(source.getBody()));
        return result;
    }
}
