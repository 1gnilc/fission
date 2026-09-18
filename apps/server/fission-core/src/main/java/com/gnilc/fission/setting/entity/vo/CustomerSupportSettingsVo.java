package com.gnilc.fission.setting.entity.vo;

import lombok.Data;

/** 客户侧可见的客服链接及服务时间文案。 */
@Data
public class CustomerSupportSettingsVo {
    /** Telegram 客服链接；未配置时为 null。 */
    private String telegramSupportLink;
    /** Telegram 频道链接；未配置时为 null。 */
    private String telegramChannelLink;
    /** Telegram 机器人链接；未配置时为 null。 */
    private String telegramBotLink;
    /** 客服服务时间的展示文案，不作为服务器时间校验规则。 */
    private String supportHours;
}
