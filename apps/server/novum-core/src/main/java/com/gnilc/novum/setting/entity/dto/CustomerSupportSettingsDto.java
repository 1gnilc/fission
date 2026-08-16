package com.gnilc.novum.setting.entity.dto;

import lombok.Data;

/** Fixed full-group replacement input for Customer Support Settings. */
@Data
public class CustomerSupportSettingsDto {
    private String telegramSupportLink;
    private String telegramChannelLink;
    private String supportHours;
}
