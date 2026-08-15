package com.gnilc.novum.content.controller;

import com.gnilc.common.utils.PageParams;
import com.gnilc.common.utils.PageResult;
import com.gnilc.common.utils.R;
import com.gnilc.novum.content.entity.dto.AnnouncementDto;
import com.gnilc.novum.content.entity.vo.AnnouncementDetailVo;
import com.gnilc.novum.content.entity.vo.AnnouncementVo;
import com.gnilc.novum.content.service.AnnouncementService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Locale;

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

    @PostMapping("/enabled/current")
    public R<AnnouncementDetailVo> getEnabledAnnouncement(Locale locale) {
        return R.success(announcementService.getEnabledAnnouncement(locale));
    }
}
