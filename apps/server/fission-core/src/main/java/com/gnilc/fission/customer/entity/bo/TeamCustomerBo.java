package com.gnilc.fission.customer.entity.bo;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.Instant;

/**
 * 某个 Customer 团队中的 L1-L3 Customer 成员。
 */
@Data
@TableName("nv_team_customer")
public class TeamCustomerBo {
    /** Team Customer 记录主键。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** Team Customer 关系创建时间。 */
    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;

    /** 团队所属 Customer ID。 */
    private Long customerId;

    /** 团队成员 Customer ID。 */
    private Long teamCustomerId;

    /** 成员相对所属 Customer 的层级，取值为 1 至 3。 */
    private Integer level;

    /** L1 Team Customer 是否已成为 Qualified Direct Referral。 */
    private Boolean qualified;
}
