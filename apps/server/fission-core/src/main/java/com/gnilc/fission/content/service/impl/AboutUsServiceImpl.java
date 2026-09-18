package com.gnilc.fission.content.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.content.dao.AboutUsVariantDao;
import com.gnilc.fission.content.entity.bo.AboutUsVariantBo;
import com.gnilc.fission.content.entity.dto.AboutUsDto;
import com.gnilc.fission.content.entity.dto.AboutUsVariantDto;
import com.gnilc.fission.content.entity.enums.ContentLocale;
import com.gnilc.fission.content.entity.vo.AboutUsContentVo;
import com.gnilc.fission.content.entity.vo.AboutUsVariantVo;
import com.gnilc.fission.content.service.AboutUsService;
import com.gnilc.fission.content.support.ContentBodyHtmlProcessor;
import com.gnilc.fission.content.support.ContentLocaleResolver;
import com.gnilc.fission.content.support.ContentVariantValidator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/** 管理关于我们单例的整组语言正文，未配置是合法空结果。 */
@Service
public class AboutUsServiceImpl implements AboutUsService {
    private final AboutUsVariantDao aboutUsVariantDao;
    private final ContentVariantValidator variantValidator;
    private final ContentLocaleResolver localeResolver;
    private final ContentBodyHtmlProcessor bodyHtmlProcessor;
    private final I18nMessageService i18nMessageService;

    public AboutUsServiceImpl(
            AboutUsVariantDao aboutUsVariantDao,
            ContentVariantValidator variantValidator,
            ContentLocaleResolver localeResolver,
            ContentBodyHtmlProcessor bodyHtmlProcessor,
            I18nMessageService i18nMessageService) {
        this.aboutUsVariantDao = aboutUsVariantDao;
        this.variantValidator = variantValidator;
        this.localeResolver = localeResolver;
        this.bodyHtmlProcessor = bodyHtmlProcessor;
        this.i18nMessageService = i18nMessageService;
    }

    @Override
    public List<AboutUsVariantVo> getVariants() {
        return aboutUsVariantDao.selectList(Wrappers.<AboutUsVariantBo>lambdaQuery()
                        .orderByAsc(AboutUsVariantBo::getLocale))
                .stream()
                .map(this::toVariantVo)
                .toList();
    }

    /** 校验完整语言组后在同一事务内替换旧正文；插入失败会回滚删除，避免单例部分丢失。 */
    @Override
    @Transactional
    public void updateAboutUs(AboutUsDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.content.variant.required"));
        variantValidator.validateBodies(dto.getVariants());
        aboutUsVariantDao.delete(Wrappers.<AboutUsVariantBo>lambdaQuery()
                .isNotNull(AboutUsVariantBo::getId));
        aboutUsVariantDao.insert(dto.getVariants().stream().map(this::toBo).toList());
    }

    /** 未配置时返回 null；有内容时按请求语言或英语回退输出，不以空内容掩盖缺少回退版本。 */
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
