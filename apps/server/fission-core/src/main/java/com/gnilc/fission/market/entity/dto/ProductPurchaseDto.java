package com.gnilc.fission.market.entity.dto;

import lombok.Data;

@Data
public class ProductPurchaseDto {
    private Long productId;
    private String paymentPassword;
}
