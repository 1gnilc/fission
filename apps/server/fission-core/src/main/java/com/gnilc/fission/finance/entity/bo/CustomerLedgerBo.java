package com.gnilc.fission.finance.entity.bo;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.gnilc.fission.finance.entity.enums.LedgerDirection;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;

/** 不可变 Customer Balance Ledger Entry。 */
@Data
@TableName("nv_customer_ledger")
public class CustomerLedgerBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** Customer Balance Ledger Entry 主键。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** Customer Balance Ledger Entry 创建时间。 */
    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;

    /** 发生余额变化的 Customer ID。 */
    private Long customerId;

    /** 本次余额变化的正数金额。 */
    private BigDecimal amount;

    /** 余额变化方向。 */
    private LedgerDirection direction;

    /** Customer Balance Ledger Entry 业务类型。 */
    private LedgerType type;

    /** 关联业务记录引用。 */
    private String ref;

    /** 余额变化前金额。 */
    private BigDecimal balanceBefore;

    /** 余额变化后金额。 */
    private BigDecimal balanceAfter;

    /** Customer Balance Ledger Entry 可选备注。 */
    private String remark;
}
