package com.gnilc.fission.deposit.entity.vo;

import lombok.Data;

/** Customer 继续未完成 Payment 的一次性导航结果。 */
@Data
public class DepositContinueVo {
    private String checkoutUrl;
}
