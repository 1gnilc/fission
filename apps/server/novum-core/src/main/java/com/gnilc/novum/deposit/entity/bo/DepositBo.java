package com.gnilc.novum.deposit.entity.bo;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.gnilc.novum.deposit.entity.enums.DepositStatus;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;

/** Customer Deposit 持久化记录。 */
@Data
@TableName("nv_deposit")
public class DepositBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;

    @TableField(fill = FieldFill.UPDATE)
    private Instant updateTime;

    private Long customerId;
    private String txnId;
    private Long channelId;
    private String channelTitle;
    private BigDecimal principal;
    private BigDecimal gift;
    private BigDecimal credit;
    private DepositStatus status;
    private Instant paidTime;
}
