package com.gnilc.novum.content.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.common.utils.PageParams;
import com.gnilc.common.utils.PageResult;
import com.gnilc.novum.content.entity.bo.AnnouncementBo;
import com.gnilc.novum.content.entity.dto.AnnouncementDto;
import com.gnilc.novum.content.entity.dto.AnnouncementRecipientQueryDto;
import com.gnilc.novum.content.entity.vo.AnnouncementDetailVo;
import com.gnilc.novum.content.entity.vo.AnnouncementInfoVo;
import com.gnilc.novum.content.entity.vo.AnnouncementRecipientVo;
import com.gnilc.novum.content.entity.vo.AnnouncementVo;

import java.util.List;
import java.util.Locale;

public interface AnnouncementService extends IService<AnnouncementBo> {
    PageResult<AnnouncementVo> getAnnouncementPage(PageParams params);
    AnnouncementInfoVo getAnnouncementInfo(Long id);
    List<AnnouncementRecipientVo> searchRecipients(AnnouncementRecipientQueryDto dto);
    void createAnnouncement(AnnouncementDto dto);
    void updateAnnouncement(Long id, AnnouncementDto dto);
    void enableAnnouncement(Long id);
    void disableAnnouncement(Long id);
    void removeAnnouncement(Long id);
    List<AnnouncementDetailVo> getApplicableAnnouncements(Locale locale);
}
