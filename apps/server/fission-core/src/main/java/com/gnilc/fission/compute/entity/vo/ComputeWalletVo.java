package com.gnilc.fission.compute.entity.vo;
import com.gnilc.common.jackson.FormatBigDecimal;
import java.math.BigDecimal;
import lombok.Data;
import com.gnilc.fission.compute.entity.ComputeWalletEarningTier;
import java.util.List;
@Data
public class ComputeWalletVo {
    @FormatBigDecimal
    private BigDecimal balance;
    @FormatBigDecimal
    private BigDecimal earningTotal;
    private String dailyEarningRate;
    private List<ComputeWalletEarningTier> earningTiers;
    private String currentTierMinimumBalance;
    private String timeZone;
}
