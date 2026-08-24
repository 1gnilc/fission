package com.gnilc.fission.content.entity.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.gnilc.fission.content.entity.enums.AnnouncementScope;
import lombok.Data;

import java.time.Instant;
import java.util.List;

/** Announcement administration contract. */
@Data
public class AnnouncementVo {
    private Long id;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant createTime;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant updateTime;
    private Boolean enabled;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant publishedAt;
    private AnnouncementScope scope;
    private Integer recipientCount;
    private List<ContentVariantVo> variants;
}
