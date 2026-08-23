package com.gnilc.fission.content.entity.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.gnilc.fission.image.annotation.ObjectKeyToUrl;
import lombok.Data;

import java.time.Instant;

/** Banner administration contract. */
@Data
public class BannerVo {
    private Long id;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant createTime;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant updateTime;
    private String imageObjectKey;
    @ObjectKeyToUrl("imageObjectKey")
    private String imageUrl;
    private Integer sort;
    private Boolean enabled;
}
