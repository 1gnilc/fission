package com.gnilc.fission.content.entity.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.gnilc.fission.image.annotation.ObjectKeyToUrl;
import lombok.Data;

import java.time.Instant;

/** Public News detail. */
@Data
public class NewsDetailVo {
    private Long id;
    @JsonIgnore
    private String coverImageObjectKey;
    @ObjectKeyToUrl("coverImageObjectKey")
    private String coverImageUrl;
    private String title;
    private String author;
    private String body;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private Instant publicationTime;
    private Long viewCount;
}
