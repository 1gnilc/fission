package com.gnilc.fission.market.entity.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ProductTransferOutDto {
    private Long orderId;
    private BigDecimal amount;
    private String paymentPassword;
}
