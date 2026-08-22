package com.gnilc.novum.content.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.novum.content.dao.AnnouncementRecipientDao;
import com.gnilc.novum.content.entity.bo.AnnouncementRecipientBo;
import com.gnilc.novum.content.service.AnnouncementRecipientService;
import org.springframework.stereotype.Service;

@Service
public class AnnouncementRecipientServiceImpl
        extends ServiceImpl<AnnouncementRecipientDao, AnnouncementRecipientBo>
        implements AnnouncementRecipientService {
}
