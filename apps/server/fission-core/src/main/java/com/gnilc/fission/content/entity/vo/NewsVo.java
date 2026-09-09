package com.gnilc.fission.content.entity.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.gnilc.fission.image.annotation.ObjectKeyToUrl;
import lombok.Data;

import java.time.Instant;
import java.util.List;

/** News with all authored Content Variants. */
@Data
public class NewsVo {
    private Long id;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant createTime;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant updateTime;
    private String coverImageObjectKey;
    @ObjectKeyToUrl("coverImageObjectKey")
    private String coverImageUrl;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant publicationTime;
    private Long viewCount;
    private Boolean enabled;
    private List<ContentVariantVo> variants;
}
