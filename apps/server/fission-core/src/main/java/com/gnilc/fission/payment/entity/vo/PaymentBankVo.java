package com.gnilc.fission.payment.entity.vo;

import lombok.Data;

import java.util.List;

/** 管理员查看的银行身份及各 Provider 路由代码。 */
@Data
public class PaymentBankVo {
    /** 支付银行 ID，独立于各 Provider 的银行路由代码。 */
    private Long id;
    /** 银行展示名称，校验后保留原值。 */
    private String name;
    /** 服务端从银行名称删除 ASCII 空格并按 Locale.ROOT 大写得到的唯一合并标识。 */
    private String symbol;
    /** 该银行当前配置的 Provider 路由代码列表。 */
    private List<PaymentProviderBankCodeVo> providerBankCodes;
    /** 是否允许客户新绑定账户或提交提现；不改写已有业务快照。 */
    private Boolean enabled;
}
