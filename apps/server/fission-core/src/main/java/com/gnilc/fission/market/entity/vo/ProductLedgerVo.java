package com.gnilc.fission.market.entity.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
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
    private Integer level;
    private ProductLedgerType type;
    @JsonSerialize(using = ToStringSerializer.class)
    private BigDecimal amount;
    private LocalDate workDate;
    private Instant createTime;
    private ProductVo product;
}
