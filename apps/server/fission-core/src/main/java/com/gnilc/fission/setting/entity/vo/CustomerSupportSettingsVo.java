package com.gnilc.fission.setting.entity.vo;

import lombok.Data;

/** Customer-facing Customer Support Settings output. */
@Data
public class CustomerSupportSettingsVo {
    private String telegramSupportLink;
    private String telegramChannelLink;
    private String telegramBotLink;
    private String supportHours;
    private String thirdPartySupportScriptUrl;
}
