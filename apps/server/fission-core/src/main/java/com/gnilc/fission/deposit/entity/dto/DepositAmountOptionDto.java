package com.gnilc.fission.deposit.entity.dto;

import lombok.Data;

/** 充值金额选项的创建或完整更新输入。 */
@Data
public class DepositAmountOptionDto {
    /** 必填的充值本金十进制字符串，单位 NGN，正数、最多十七位整数和两位有效小数；不接受指数表示。 */
    private String amount;
    /** 必填的赠金十进制字符串，单位 NGN，非负、最多十七位整数和两位有效小数；无赠金时传零。 */
    private String gift;
}
