package com.gnilc.fission.content.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.common.utils.PageParams;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.content.entity.bo.BannerBo;
import com.gnilc.fission.content.entity.dto.BannerDto;
import com.gnilc.fission.content.entity.vo.BannerCarouselItemVo;
import com.gnilc.fission.content.entity.vo.BannerVo;

import java.util.List;

public interface BannerService extends IService<BannerBo> {
    PageResult<BannerVo> getBannerPage(PageParams params);
    void createBanner(BannerDto dto);
    void updateBanner(Long id, BannerDto dto);
    void enableBanner(Long id);
    void disableBanner(Long id);
    void removeBanner(Long id);
    List<BannerCarouselItemVo> getEnabledBanners();
}
