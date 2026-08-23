package com.gnilc.fission.market.entity.bo;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Data
@TableName("nv_customer_product_order")
public class ProductOrderBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;
    private Integer del;
    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;
    @TableField(fill = FieldFill.UPDATE)
    private Instant updateTime;
    private String orderNo;
    private Long customerId;
    private Long productId;
    private Instant startTime;
    private Instant endTime;
    private Integer completedDays;
    private BigDecimal amount;
    private BigDecimal earnedAmount;
    private BigDecimal earningBalance;
    private BigDecimal lastEarning;
    private LocalDate lastEarningDate;
}
