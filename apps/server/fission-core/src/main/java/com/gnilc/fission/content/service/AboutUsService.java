package com.gnilc.fission.content.service;

import com.gnilc.fission.content.entity.dto.AboutUsDto;
import com.gnilc.fission.content.entity.vo.AboutUsContentVo;
import com.gnilc.fission.content.entity.vo.AboutUsVariantVo;

import java.util.List;
import java.util.Locale;

/** 管理关于我们单例的整组语言正文，未配置是合法空结果。 */
public interface AboutUsService {
    List<AboutUsVariantVo> getVariants();

    void updateAboutUs(AboutUsDto dto);

    AboutUsContentVo getCurrent(Locale locale);
}
