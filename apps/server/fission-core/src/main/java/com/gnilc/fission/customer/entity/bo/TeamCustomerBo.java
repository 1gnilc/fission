package com.gnilc.fission.customer.entity.bo;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.Instant;

/** 从一名祖先客户观察的 L1 至 L3 团队关系记录。 */
@Data
@TableName("nv_team_customer")
public class TeamCustomerBo {
    /** 记录主键。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 记录创建时间，使用 UTC 时间点。 */
    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;

    /** 客户主键，与 RBAC 用户主键不同。 */
    private Long customerId;

    /** 团队成员的客户主键。 */
    private Long teamCustomerId;

    /** 团队成员相对所属客户的推荐层级，取 1、2、3。 */
    private Integer level;

    /** L1 直接推荐关系是否已取得首次充值资格；L2 和 L3 不参与该资格。 */
    private Boolean qualified;
}
