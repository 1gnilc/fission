package com.gnilc.fission.content.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.fission.content.dao.AboutUsVariantDao;
import com.gnilc.fission.content.entity.bo.AboutUsVariantBo;
import com.gnilc.fission.content.service.AboutUsVariantService;
import org.springframework.stereotype.Service;

@Service
public class AboutUsVariantServiceImpl
        extends ServiceImpl<AboutUsVariantDao, AboutUsVariantBo>
        implements AboutUsVariantService {
}
