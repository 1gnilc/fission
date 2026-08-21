package com.gnilc.novum.content.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageParams;
import com.gnilc.common.utils.PageResult;
import com.gnilc.novum.content.dao.AnnouncementDao;
import com.gnilc.novum.content.dao.AnnouncementVariantDao;
import com.gnilc.novum.content.entity.bo.AnnouncementBo;
import com.gnilc.novum.content.entity.bo.AnnouncementVariantBo;
import com.gnilc.novum.content.entity.dto.AnnouncementDto;
import com.gnilc.novum.content.entity.dto.ContentVariantDto;
import com.gnilc.novum.content.entity.vo.AnnouncementDetailVo;
import com.gnilc.novum.content.entity.vo.AnnouncementVo;
import com.gnilc.novum.content.entity.vo.ContentVariantVo;
import com.gnilc.novum.content.service.AnnouncementService;
import com.gnilc.novum.content.support.ContentBodyHtmlProcessor;
import com.gnilc.novum.content.support.ContentLocaleResolver;
import com.gnilc.novum.content.support.ContentVariantValidator;
import com.gnilc.novum.content.support.TransactionScopedContentLock;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class AnnouncementServiceImpl extends ServiceImpl<AnnouncementDao, AnnouncementBo>
        implements AnnouncementService {
    private final AnnouncementVariantDao announcementVariantDao;
    private final ContentVariantValidator variantValidator;
    private final ContentLocaleResolver localeResolver;
    private final ContentBodyHtmlProcessor bodyHtmlProcessor;
    private final TransactionScopedContentLock contentLock;
    private final I18nMessageService i18nMessageService;

    public AnnouncementServiceImpl(
            AnnouncementVariantDao announcementVariantDao,
            ContentVariantValidator variantValidator,
            ContentLocaleResolver localeResolver,
            ContentBodyHtmlProcessor bodyHtmlProcessor,
            TransactionScopedContentLock contentLock,
            I18nMessageService i18nMessageService) {
        this.announcementVariantDao = announcementVariantDao;
        this.variantValidator = variantValidator;
        this.localeResolver = localeResolver;
        this.bodyHtmlProcessor = bodyHtmlProcessor;
        this.contentLock = contentLock;
        this.i18nMessageService = i18nMessageService;
    }

    @Override
    public PageResult<AnnouncementVo> getAnnouncementPage(PageParams params) {
        PageParams query = params == null ? new PageParams() : params;
        IPage<AnnouncementBo> page = lambdaQuery()
                .orderByAsc(AnnouncementBo::getId)
                .page(query.getPage());
        Map<Long, List<ContentVariantVo>> variants = loadVariants(
                page.getRecords().stream().map(AnnouncementBo::getId).toList());
        List<AnnouncementVo> items = page.getRecords().stream()
                .map(announcement -> toAdminVo(
                        announcement,
                        variants.getOrDefault(announcement.getId(), List.of())))
                .toList();
        return PageResult.of(page, items);
    }

    @Override
    @Transactional
    public void createAnnouncement(AnnouncementDto dto) {
        Preconditions.checkArgument(dto != null, i18nMessageService.get("system.content.announcement.required"));
        variantValidator.validate(dto.getVariants());
        AnnouncementBo announcement = new AnnouncementBo();
        announcement.setEnabled(false);
        save(announcement);
        saveVariants(announcement.getId(), dto.getVariants());
    }

    @Override
    @Transactional
    public void updateAnnouncement(Long id, AnnouncementDto dto) {
        AnnouncementBo announcement = requireAnnouncement(id);
        Preconditions.checkArgument(dto != null, i18nMessageService.get("system.content.announcement.required"));
        variantValidator.validate(dto.getVariants());
        announcementVariantDao.delete(Wrappers.<AnnouncementVariantBo>lambdaQuery()
                .eq(AnnouncementVariantBo::getAnnouncementId, id));
        saveVariants(id, dto.getVariants());
        updateById(announcement);
    }

    @Override
    @Transactional
    public void enableAnnouncement(Long id) {
        contentLock.acquire(TransactionScopedContentLock.ANNOUNCEMENT_ENABLE);
        AnnouncementBo announcement = requireAnnouncement(id);
        if (Boolean.TRUE.equals(announcement.getEnabled())) {
            return;
        }
        Preconditions.checkCondition(
                !lambdaQuery().eq(AnnouncementBo::getEnabled, true).exists(),
                i18nMessageService.get("system.content.announcement.enabledLimit"));
        announcement.setEnabled(true);
        updateById(announcement);
    }

    @Override
    @Transactional
    public void disableAnnouncement(Long id) {
        AnnouncementBo announcement = requireAnnouncement(id);
        announcement.setEnabled(false);
        updateById(announcement);
    }

    @Override
    @Transactional
    public void removeAnnouncement(Long id) {
        requireAnnouncement(id);
        removeById(id);
    }

    @Override
    public AnnouncementDetailVo getEnabledAnnouncement(Locale locale) {
        AnnouncementBo announcement = lambdaQuery()
                .eq(AnnouncementBo::getEnabled, true)
                .one();
        if (announcement == null) {
            return null;
        }
        List<ContentVariantVo> variants = loadVariants(List.of(announcement.getId()))
                .getOrDefault(announcement.getId(), List.of());
        ContentVariantVo variant = localeResolver.resolve(locale, variants);
        AnnouncementDetailVo result = new AnnouncementDetailVo();
        result.setId(announcement.getId());
        result.setTitle(variant.getTitle());
        result.setBody(bodyHtmlProcessor.present(variant.getBody()));
        return result;
    }

    private AnnouncementBo requireAnnouncement(Long id) {
        Preconditions.checkArgument(id != null, i18nMessageService.get("system.content.selection.required"));
        AnnouncementBo announcement = getById(id);
        Preconditions.checkCondition(announcement != null,
                i18nMessageService.get("system.content.announcement.notFound"));
        return announcement;
    }

    private void saveVariants(Long announcementId, List<ContentVariantDto> variants) {
        for (ContentVariantDto source : variants) {
            AnnouncementVariantBo variant = new AnnouncementVariantBo();
            variant.setAnnouncementId(announcementId);
            variant.setLocale(source.getLocale());
            variant.setTitle(source.getTitle());
            variant.setBody(source.getBody());
            announcementVariantDao.insert(variant);
        }
    }

    private Map<Long, List<ContentVariantVo>> loadVariants(Collection<Long> announcementIds) {
        if (announcementIds.isEmpty()) {
            return Map.of();
        }
        return announcementVariantDao.selectList(Wrappers.<AnnouncementVariantBo>lambdaQuery()
                        .in(AnnouncementVariantBo::getAnnouncementId, announcementIds)
                        .orderByAsc(AnnouncementVariantBo::getLocale))
                .stream()
                .collect(Collectors.groupingBy(
                        AnnouncementVariantBo::getAnnouncementId,
                        Collectors.mapping(this::toVariantVo, Collectors.toList())));
    }

    private ContentVariantVo toVariantVo(AnnouncementVariantBo variant) {
        ContentVariantVo result = new ContentVariantVo();
        result.setLocale(variant.getLocale());
        result.setTitle(variant.getTitle());
        result.setBody(bodyHtmlProcessor.present(variant.getBody()));
        return result;
    }

    private AnnouncementVo toAdminVo(
            AnnouncementBo announcement,
            List<ContentVariantVo> variants) {
        AnnouncementVo result = new AnnouncementVo();
        BeanUtils.copyProperties(announcement, result);
        result.setVariants(variants.stream()
                .sorted(Comparator.comparing(ContentVariantVo::getLocale))
                .toList());
        return result;
    }
}
