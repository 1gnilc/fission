package com.gnilc.fission.market.entity.dto;

import lombok.Data;

import java.math.BigDecimal;

/** 当前客户将订单收益转入可用余额的输入。 */
@Data
public class ProductTransferOutDto {
    /** 客户收益产品订单主键。 */
    private Long orderId;
    /** 本次转出的收益金额，单位为 NGN、最多两位小数，至少 0.01 且不得超过订单收益余额；不可转出本金。 */
    private BigDecimal amount;
    /** 当前客户的六位支付密码明文，用于本次资金操作验证。 */
    private String paymentPassword;
}
