package com.gnilc.novum.content.entity.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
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
    private List<ContentVariantVo> variants;
}
