package com.gnilc.fission.compute.entity.dto;
import java.math.BigDecimal;
import lombok.Data;
import lombok.ToString;
@Data
public class ComputeWalletTransferDto {
    private BigDecimal amount;
    @ToString.Exclude
    private String paymentPassword;
}
