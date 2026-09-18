package com.gnilc.fission.content.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageParams;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.content.dao.BannerDao;
import com.gnilc.fission.content.entity.bo.BannerBo;
import com.gnilc.fission.content.entity.dto.BannerDto;
import com.gnilc.fission.content.entity.vo.BannerCarouselItemVo;
import com.gnilc.fission.content.entity.vo.BannerVo;
import com.gnilc.fission.content.service.BannerService;
import com.gnilc.fission.content.support.TransactionScopedContentLock;
import com.gnilc.fission.image.service.ImageService;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 管理轮播图片及启用数量限制，并按稳定顺序提供启用项。 */
@Service
public class BannerServiceImpl extends ServiceImpl<BannerDao, BannerBo> implements BannerService {
    private static final long MAX_ENABLED_BANNERS = 10L;

    private final ImageService imageService;
    private final TransactionScopedContentLock contentLock;
    private final I18nMessageService i18nMessageService;

    public BannerServiceImpl(
            ImageService imageService,
            TransactionScopedContentLock contentLock,
            I18nMessageService i18nMessageService) {
        this.imageService = imageService;
        this.contentLock = contentLock;
        this.i18nMessageService = i18nMessageService;
    }

    @Override
    public PageResult<BannerVo> getBannerPage(PageParams params) {
        PageParams query = params == null ? new PageParams() : params;
        IPage<BannerBo> page = lambdaQuery()
                .orderByAsc(BannerBo::getSort, BannerBo::getId)
                .page(query.getPage());
        return PageResult.of(page, page.getRecords().stream().map(this::toVo).toList());
    }

    /** 创建初始停用的轮播项；引用图片必须已完成上传，顺序不得为负。 */
    @Override
    @Transactional
    public void createBanner(BannerDto dto) {
        validateBanner(dto);
        BannerBo banner = new BannerBo();
        banner.setImageObjectKey(dto.getImageObjectKey());
        banner.setSort(dto.getSort());
        banner.setEnabled(false);
        save(banner);
    }

    @Override
    @Transactional
    public void updateBanner(Long id, BannerDto dto) {
        BannerBo banner = requireBanner(id);
        validateBanner(dto);
        banner.setImageObjectKey(dto.getImageObjectKey());
        banner.setSort(dto.getSort());
        updateById(banner);
    }

    /** 在共享数据库锁内检查最多十个启用项；重复启用不占用新名额。 */
    @Override
    @Transactional
    public void enableBanner(Long id) {
        // 数量限制跨越多条轮播记录，必须先锁定共享约束行，避免并发启用同时通过计数检查。
        contentLock.acquire(TransactionScopedContentLock.BANNER_ENABLE);
        BannerBo banner = requireBanner(id);
        if (Boolean.TRUE.equals(banner.getEnabled())) {
            return;
        }
        long enabledCount = lambdaQuery().eq(BannerBo::getEnabled, true).count();
        Preconditions.checkCondition(enabledCount < MAX_ENABLED_BANNERS,
                i18nMessageService.get("system.content.banner.enabledLimit"));
        banner.setEnabled(true);
        updateById(banner);
    }

    @Override
    @Transactional
    public void disableBanner(Long id) {
        BannerBo banner = requireBanner(id);
        banner.setEnabled(false);
        updateById(banner);
    }

    @Override
    @Transactional
    public void removeBanner(Long id) {
        requireBanner(id);
        removeById(id);
    }

    @Override
    public List<BannerCarouselItemVo> getEnabledBanners() {
        return lambdaQuery()
                .eq(BannerBo::getEnabled, true)
                .orderByAsc(BannerBo::getSort, BannerBo::getId)
                .list()
                .stream()
                .map(banner -> {
                    BannerCarouselItemVo item = new BannerCarouselItemVo();
                    item.setId(banner.getId());
                    item.setImageObjectKey(banner.getImageObjectKey());
                    return item;
                })
                .toList();
    }

    private void validateBanner(BannerDto dto) {
        Preconditions.checkArgument(dto != null && imageService.isReady(dto.getImageObjectKey()),
                i18nMessageService.get("system.content.image.invalid"));
        Preconditions.checkArgument(dto.getSort() != null && dto.getSort() >= 0,
                i18nMessageService.get("system.content.banner.sort.invalid"));
    }

    private BannerBo requireBanner(Long id) {
        Preconditions.checkArgument(id != null, i18nMessageService.get("system.content.selection.required"));
        BannerBo banner = getById(id);
        Preconditions.checkCondition(banner != null, i18nMessageService.get("system.content.banner.notFound"));
        return banner;
    }

    private BannerVo toVo(BannerBo banner) {
        BannerVo result = new BannerVo();
        BeanUtils.copyProperties(banner, result);
        return result;
    }
}
