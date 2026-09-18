package com.gnilc.fission.payment.entity.bo;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import lombok.Data;
import lombok.ToString;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;

@Data
@TableName("nv_payment_channel")
public class PaymentChannelBo implements Serializable {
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
    private PaymentProvider provider;
    private String providerChannelCode;
    private String mchId;
    private String appId;
    private String collectionEndpoint;

    @ToString.Exclude
    private String collectionSecret;

    private String transferEndpoint;

    @ToString.Exclude
    private String transferSecret;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String collectionOrderQueryEndpoint;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @ToString.Exclude
    private String collectionOrderQuerySecret;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String transferOrderQueryEndpoint;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @ToString.Exclude
    private String transferOrderQuerySecret;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String mchBalanceQueryEndpoint;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @ToString.Exclude
    private String mchBalanceQuerySecret;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String bankListQueryEndpoint;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    @ToString.Exclude
    private String bankListQuerySecret;

    private Integer priority;
    private Boolean enabled;
    private BigDecimal availableBalance;
}
