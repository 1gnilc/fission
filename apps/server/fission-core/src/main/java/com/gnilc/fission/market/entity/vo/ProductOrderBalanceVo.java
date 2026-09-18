package com.gnilc.fission.market.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import lombok.Data;

import java.math.BigDecimal;

/** 仍有正数收益余额、可发起收益转出的订单摘要。 */
@Data
public class ProductOrderBalanceVo {
    /** 客户收益产品订单主键。 */
    private Long orderId;
    /** 收益产品订单的唯一业务编号。 */
    private String orderNo;
    /** 尚未转入客户可用余额的收益，单位为 NGN、两位小数，不包含订单本金。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal earningBalance;
}
