package com.gnilc.fission.content.entity.dto;

import com.gnilc.common.utils.PageParams;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.Instant;

@Data
@EqualsAndHashCode(callSuper = true)
public class NewsQueryDto extends PageParams {
    private String title;
    private Boolean enabled;
    private Instant publicationTimeFrom;
    private Instant publicationTimeTo;
}
