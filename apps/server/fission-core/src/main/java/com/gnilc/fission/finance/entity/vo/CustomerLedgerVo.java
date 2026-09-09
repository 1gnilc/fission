package com.gnilc.fission.finance.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.finance.entity.enums.LedgerDirection;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

/** 包含所属 Customer 与业务引用的完整余额账本记录。 */
@Data
public class CustomerLedgerVo {
    private Long id;
    private Long customerId;
    private String dialCode;
    private String phone;
    private String nickname;
    private LedgerType type;
    private LedgerDirection direction;
    @FormatBigDecimal
    private BigDecimal amount;
    private String ref;
    @FormatBigDecimal
    private BigDecimal balanceBefore;
    @FormatBigDecimal
    private BigDecimal balanceAfter;
    private String remark;
    private Instant createTime;
}
