package com.gnilc.fission.setting.entity.dto;

import lombok.Data;

/** 支付完成后允许跳转来源的配置输入。 */
@Data
public class PaymentSettingDto {
    /** 必填的逗号分隔跳转来源列表；要求规范 HTTPS 来源，localhost 和 127.0.0.1 允许 HTTP，拒绝重复来源。 */
    private String redirectOrigins;
}
