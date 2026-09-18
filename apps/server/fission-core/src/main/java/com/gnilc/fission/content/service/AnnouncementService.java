package com.gnilc.fission.content.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.gnilc.common.utils.PageParams;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.content.entity.bo.AnnouncementBo;
import com.gnilc.fission.content.entity.dto.AnnouncementDto;
import com.gnilc.fission.content.entity.dto.AnnouncementRecipientQueryDto;
import com.gnilc.fission.content.entity.vo.AnnouncementDetailVo;
import com.gnilc.fission.content.entity.vo.AnnouncementInfoVo;
import com.gnilc.fission.content.entity.vo.AnnouncementRecipientVo;
import com.gnilc.fission.content.entity.vo.AnnouncementVo;

import java.util.List;
import java.util.Locale;

/** 管理公告受众、发布状态和从属内容，按当前访问身份返回全部适用公告。 */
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
