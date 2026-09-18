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

/** 每名客户每个 UTC 小时至多一条的持久化活跃事实。 */
@Data
@TableName("nv_customer_activity_hour")
public class CustomerActivityHourBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 记录主键。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 首次记录该客户在此小时内活跃事实的 UTC 时间点。 */
    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;

    /** 客户主键，与 RBAC 用户主键不同。 */
    private Long customerId;

    /** 发生客户活动的 UTC 整点；同一客户同一小时至多一条。 */
    private Instant activeHour;
}
