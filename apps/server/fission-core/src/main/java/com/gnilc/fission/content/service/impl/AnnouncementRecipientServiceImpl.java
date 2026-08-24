package com.gnilc.fission.content.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.fission.content.dao.AnnouncementRecipientDao;
import com.gnilc.fission.content.entity.bo.AnnouncementRecipientBo;
import com.gnilc.fission.content.service.AnnouncementRecipientService;
import org.springframework.stereotype.Service;

@Service
public class AnnouncementRecipientServiceImpl
        extends ServiceImpl<AnnouncementRecipientDao, AnnouncementRecipientBo>
        implements AnnouncementRecipientService {
}
