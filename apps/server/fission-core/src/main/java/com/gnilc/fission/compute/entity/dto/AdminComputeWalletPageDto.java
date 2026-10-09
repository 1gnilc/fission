package com.gnilc.fission.compute.entity.dto;
import java.time.Instant;
import lombok.Data;
import lombok.EqualsAndHashCode;
@Data
@EqualsAndHashCode(callSuper = true)
public class AdminComputeWalletPageDto extends ComputeWalletPageDto {
    private String dialCode;
    private String phone;
    private Instant createdFrom;
    private Instant createdTo;
}
