package com.gnilc.fission.content.controller;

import com.gnilc.common.utils.PageParams;
import com.gnilc.common.utils.PageResult;
import com.gnilc.common.utils.R;
import com.gnilc.fission.content.entity.dto.AnnouncementDto;
import com.gnilc.fission.content.entity.dto.AnnouncementRecipientQueryDto;
import com.gnilc.fission.content.entity.vo.AnnouncementDetailVo;
import com.gnilc.fission.content.entity.vo.AnnouncementInfoVo;
import com.gnilc.fission.content.entity.vo.AnnouncementRecipientVo;
import com.gnilc.fission.content.entity.vo.AnnouncementVo;
import com.gnilc.fission.content.service.AnnouncementService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Locale;

/** 公告管理与适用公告查询入口；启用、受众和语言内容由业务层维护。 */
@RestController
@RequestMapping("/announcement")
public class AnnouncementController {
    private final AnnouncementService announcementService;

    public AnnouncementController(AnnouncementService announcementService) {
        this.announcementService = announcementService;
    }

    @PostMapping("/page")
    public R<PageResult<AnnouncementVo>> getAnnouncementPage(@RequestBody PageParams params) {
        return R.success(announcementService.getAnnouncementPage(params));
    }

    @PostMapping("/info/{id}")
    public R<AnnouncementInfoVo> getAnnouncementInfo(@PathVariable("id") Long id) {
        return R.success(announcementService.getAnnouncementInfo(id));
    }

    @PostMapping("/recipient/search")
    public R<List<AnnouncementRecipientVo>> searchAnnouncementRecipients(
            @RequestBody AnnouncementRecipientQueryDto dto) {
        return R.success(announcementService.searchRecipients(dto));
    }

    @PostMapping("/create")
    public R<?> createAnnouncement(@RequestBody AnnouncementDto dto) {
        announcementService.createAnnouncement(dto);
        return R.success();
    }

    @PostMapping("/update/{id}")
    public R<?> updateAnnouncement(
            @PathVariable("id") Long id,
            @RequestBody AnnouncementDto dto) {
        announcementService.updateAnnouncement(id, dto);
        return R.success();
    }

    @PostMapping("/enable/{id}")
    public R<?> enableAnnouncement(@PathVariable("id") Long id) {
        announcementService.enableAnnouncement(id);
        return R.success();
    }

    @PostMapping("/disable/{id}")
    public R<?> disableAnnouncement(@PathVariable("id") Long id) {
        announcementService.disableAnnouncement(id);
        return R.success();
    }

    @PostMapping("/remove/{id}")
    public R<?> removeAnnouncement(@PathVariable("id") Long id) {
        announcementService.removeAnnouncement(id);
        return R.success();
    }

    @PostMapping("/applicable/list")
    public R<List<AnnouncementDetailVo>> getApplicableAnnouncements(Locale locale) {
        return R.success(announcementService.getApplicableAnnouncements(locale));
    }
}
