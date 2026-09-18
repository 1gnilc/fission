package com.gnilc.fission.setting.entity.vo;

import lombok.Data;

/** 当前支付跳转来源配置。 */
@Data
public class PaymentSettingVo {
    /** 规范化后以逗号分隔的允许跳转来源；尚未配置时为 null。 */
    private String redirectOrigins;
}
