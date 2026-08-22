package com.gnilc.novum.content.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.novum.content.dao.AboutUsVariantDao;
import com.gnilc.novum.content.entity.bo.AboutUsVariantBo;
import com.gnilc.novum.content.service.AboutUsVariantService;
import org.springframework.stereotype.Service;

@Service
public class AboutUsVariantServiceImpl
        extends ServiceImpl<AboutUsVariantDao, AboutUsVariantBo>
        implements AboutUsVariantService {
}
