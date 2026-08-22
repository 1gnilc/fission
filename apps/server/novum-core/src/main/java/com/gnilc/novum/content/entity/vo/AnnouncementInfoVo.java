package com.gnilc.novum.content.entity.vo;

import com.gnilc.novum.content.entity.enums.AnnouncementScope;
import lombok.Data;

import java.util.List;

@Data
public class AnnouncementInfoVo {
    private Long id;
    private Boolean enabled;
    private AnnouncementScope scope;
    private List<ContentVariantVo> variants;
    private List<AnnouncementRecipientVo> recipients;
}
