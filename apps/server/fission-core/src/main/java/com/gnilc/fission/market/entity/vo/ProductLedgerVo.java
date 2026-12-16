package com.gnilc.fission.market.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.market.entity.enums.ProductLedgerType;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Data
public class ProductLedgerVo {
    private Long id;
    private Long orderId;
    private String orderNo;
    private ProductLedgerType type;
    @FormatBigDecimal
    private BigDecimal amount;
    @FormatBigDecimal
    private BigDecimal vipBonusAmount;
    private LocalDate workDate;
    private Instant createTime;
    private ProductVo product;
}
