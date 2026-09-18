package com.gnilc.fission.content.controller;

import com.gnilc.common.utils.R;
import com.gnilc.fission.content.entity.dto.AboutUsDto;
import com.gnilc.fission.content.entity.vo.AboutUsContentVo;
import com.gnilc.fission.content.entity.vo.AboutUsVariantVo;
import com.gnilc.fission.content.service.AboutUsService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Locale;

/** 关于我们单例内容的管理及公开读取入口。 */
@RestController
@RequestMapping("/about-us")
public class AboutUsController {
    private final AboutUsService aboutUsService;

    public AboutUsController(AboutUsService aboutUsService) {
        this.aboutUsService = aboutUsService;
    }

    @PostMapping("/info")
    public R<List<AboutUsVariantVo>> getAboutUs() {
        return R.success(aboutUsService.getVariants());
    }

    @PostMapping("/update")
    public R<?> updateAboutUs(@RequestBody AboutUsDto dto) {
        aboutUsService.updateAboutUs(dto);
        return R.success();
    }

    @PostMapping("/current")
    public R<AboutUsContentVo> getCurrentAboutUs(Locale locale) {
        return R.success(aboutUsService.getCurrent(locale));
    }
}
