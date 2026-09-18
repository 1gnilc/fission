package com.gnilc.fission.deposit.entity.vo;

import lombok.Data;

/** 再次打开已有收银台的导航结果，不新建支付交易。 */
@Data
public class DepositContinueVo {
    /** 原交易已保存的收银台 HTTPS 地址。 */
    private String checkoutUrl;
}
