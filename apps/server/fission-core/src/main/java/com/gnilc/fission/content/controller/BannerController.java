package com.gnilc.fission.content.controller;

import com.gnilc.common.utils.PageParams;
import com.gnilc.common.utils.PageResult;
import com.gnilc.common.utils.R;
import com.gnilc.fission.content.entity.dto.BannerDto;
import com.gnilc.fission.content.entity.vo.BannerCarouselItemVo;
import com.gnilc.fission.content.entity.vo.BannerVo;
import com.gnilc.fission.content.service.BannerService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 轮播图片管理与公开展示入口，写入授权独立于公开读取。 */
@RestController
@RequestMapping("/banner")
public class BannerController {
    private final BannerService bannerService;

    public BannerController(BannerService bannerService) {
        this.bannerService = bannerService;
    }

    @PostMapping("/page")
    public R<PageResult<BannerVo>> getBannerPage(@RequestBody PageParams params) {
        return R.success(bannerService.getBannerPage(params));
    }

    @PostMapping("/create")
    public R<?> createBanner(@RequestBody BannerDto dto) {
        bannerService.createBanner(dto);
        return R.success();
    }

    @PostMapping("/update/{id}")
    public R<?> updateBanner(@PathVariable("id") Long id, @RequestBody BannerDto dto) {
        bannerService.updateBanner(id, dto);
        return R.success();
    }

    @PostMapping("/enable/{id}")
    public R<?> enableBanner(@PathVariable("id") Long id) {
        bannerService.enableBanner(id);
        return R.success();
    }

    @PostMapping("/disable/{id}")
    public R<?> disableBanner(@PathVariable("id") Long id) {
        bannerService.disableBanner(id);
        return R.success();
    }

    @PostMapping("/remove/{id}")
    public R<?> removeBanner(@PathVariable("id") Long id) {
        bannerService.removeBanner(id);
        return R.success();
    }

    @PostMapping("/enabled/list")
    public R<List<BannerCarouselItemVo>> getEnabledBanners() {
        return R.success(bannerService.getEnabledBanners());
    }
}
