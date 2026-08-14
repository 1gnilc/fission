package com.gnilc.novum.deposit.entity.bo;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.ToString;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;

/** Deposit Channel 持久化记录。 */
@Data
@TableName("nv_deposit_channel")
public class DepositChannelBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    private Integer del;

    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;

    @TableField(fill = FieldFill.UPDATE)
    private Instant updateTime;

    private String title;

    private String name;

    private String gateway;

    private String code;

    @ToString.Exclude
    private String secret;

    private BigDecimal minAmount;

    private BigDecimal maxAmount;

    private Boolean status;
}
