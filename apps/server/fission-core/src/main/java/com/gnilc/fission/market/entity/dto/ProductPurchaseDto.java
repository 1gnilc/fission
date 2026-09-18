package com.gnilc.fission.market.entity.dto;

import lombok.Data;

/** 当前客户使用支付密码购买收益产品的输入。 */
@Data
public class ProductPurchaseDto {
    /** 收益产品主键。 */
    private Long productId;
    /** 当前客户的六位支付密码明文，用于本次资金操作验证。 */
    private String paymentPassword;
}
