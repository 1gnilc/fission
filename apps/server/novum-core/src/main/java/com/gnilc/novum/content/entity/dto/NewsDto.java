package com.gnilc.novum.content.entity.dto;

import lombok.Data;

import java.time.Instant;
import java.util.List;

@Data
public class NewsDto {
    private String coverImageObjectKey;
    private Instant publicationTime;
    private List<ContentVariantDto> variants;
}
