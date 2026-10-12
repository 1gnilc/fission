package com.gnilc.fission.compute.entity;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonPropertyOrder({"minimumBalance", "dailyEarningRate"})
public class ComputeWalletEarningTier {
    private String minimumBalance;
    private String dailyEarningRate;
}
