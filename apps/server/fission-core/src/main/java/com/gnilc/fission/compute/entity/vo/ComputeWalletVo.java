package com.gnilc.fission.compute.entity.vo;
import com.gnilc.common.jackson.FormatBigDecimal;
import java.math.BigDecimal;
import lombok.Data;
@Data
public class ComputeWalletVo {
    @FormatBigDecimal
    private BigDecimal balance;
    @FormatBigDecimal
    private BigDecimal earningTotal;
    private String dailyEarningRate;
    private String timeZone;
}
