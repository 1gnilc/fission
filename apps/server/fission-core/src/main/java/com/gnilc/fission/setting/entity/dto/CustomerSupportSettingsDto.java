package com.gnilc.fission.setting.entity.dto;

import lombok.Data;

/** 客服配置整组替换输入，未提交的可选链接按 null 清除。 */
@Data
public class CustomerSupportSettingsDto {
    /** Telegram 客服链接；null 清除该链接；非 null 必须为带路径的 https://t.me 链接、至多 4000 个字符。 */
    private String telegramSupportLink;
    /** Telegram 频道链接；null 清除该链接；非 null 必须为带路径的 https://t.me 链接、至多 4000 个字符。 */
    private String telegramChannelLink;
    /** Telegram 机器人链接；null 清除该链接；非 null 必须为带路径的 https://t.me 链接、至多 4000 个字符。 */
    private String telegramBotLink;
    /** 必填的客服服务时间展示文案，非空白且至多 4000 个字符；不解析为时间限制。 */
    private String supportHours;
}
