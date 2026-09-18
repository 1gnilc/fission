package com.gnilc.fission.market.entity.dto;

import lombok.Data;

/** 当前客户领取指定订单本工作日收益的输入。 */
@Data
public class ProductCompleteWorkDto {
    /** 客户收益产品订单主键。 */
    private Long orderId;
}
