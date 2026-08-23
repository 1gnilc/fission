package com.gnilc.fission.content.entity.dto;

import com.gnilc.fission.content.entity.enums.AnnouncementScope;
import lombok.Data;

import java.util.List;

@Data
public class AnnouncementDto {
    private AnnouncementScope scope;
    private List<Long> recipientIds;
    private List<ContentVariantDto> variants;
}
