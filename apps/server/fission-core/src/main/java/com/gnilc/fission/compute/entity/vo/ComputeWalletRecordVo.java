package com.gnilc.fission.compute.entity.vo;
import com.gnilc.fission.compute.entity.enums.ComputeWalletRecordType;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import lombok.Data;
import com.gnilc.common.jackson.FormatBigDecimal;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
@Data
public class ComputeWalletRecordVo {
    private Long id;
    private Long customerId;
    private ComputeWalletRecordType type;
    @FormatBigDecimal
    private BigDecimal amount;
    @FormatBigDecimal
    private BigDecimal balanceBefore;
    @FormatBigDecimal
    private BigDecimal balanceAfter;
    private LocalDate settlementDate;
    @FormatBigDecimal
    private BigDecimal settlementBalance;
    @JsonSerialize(using = ToStringSerializer.class)
    private BigDecimal earningRate;
    private Instant createTime;
    private String dialCode;
    private String phone;
}
