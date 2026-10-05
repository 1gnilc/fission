package com.gnilc.fission.compute.entity.bo;
import com.gnilc.fission.compute.entity.enums.ComputeWalletRecordType;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import lombok.Data;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.IdType;
@Data
@TableName("nv_compute_wallet_record")
public class ComputeWalletRecordBo {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long customerId;
    private ComputeWalletRecordType type;
    private BigDecimal amount;
    private BigDecimal balanceBefore;
    private BigDecimal balanceAfter;
    private LocalDate settlementDate;
    private BigDecimal settlementBalance;
    private BigDecimal earningRate;
    private Instant createTime;
}
