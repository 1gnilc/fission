package com.gnilc.fission.customer.entity.bo;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;

/** 每名 Customer 每个 UTC 小时最多一条的活跃事实。 */
@Data
@TableName("nv_customer_activity_hour")
public class CustomerActivityHourBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 活跃事实主键。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 首次记录该小时活跃事实的时间。 */
    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;

    /** Customer ID。 */
    private Long customerId;

    /** UTC 整点。 */
    private Instant activeHour;
}
