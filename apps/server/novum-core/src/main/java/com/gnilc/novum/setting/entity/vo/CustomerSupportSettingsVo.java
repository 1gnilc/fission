package com.gnilc.novum.setting.entity.vo;

import lombok.Data;

/** Customer-facing Customer Support Settings output. */
@Data
public class CustomerSupportSettingsVo {
    private String telegramSupportLink;
    private String telegramChannelLink;
    private String supportHours;
}
