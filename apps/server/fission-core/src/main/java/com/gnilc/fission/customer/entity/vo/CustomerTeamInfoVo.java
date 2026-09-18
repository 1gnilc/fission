package com.gnilc.fission.customer.entity.vo;

import lombok.Data;

/** 后台指定客户的团队人数与推荐档位概览。 */
@Data
public class CustomerTeamInfoVo {
    /** 不可变的六位数字邀请码，保留前导零，000000 不可用。 */
    private String invitationCode;
    /** 当前推荐奖励档位：REGULAR、GOLD、PLATINUM 或 DIAMOND，与 L1 至 L3 推荐层级不同。 */
    private String referralTier;
    /** 是否启用推荐档位自动晋级；手工设档后关闭，重新开启时按当前有效直推人数补足档位且不降级。 */
    private Boolean autoTier;
    /** 已获得首次充值资格的直接推荐人数，每名直接推荐客户最多计入一次，不受真实客户统计分类影响。 */
    private Long qualifiedCount;
    /** L1 直接邀请注册人数，不按真实客户统计分类筛除。 */
    private Long directRegistrationCount;
    /** L1 推荐层级的团队人数，不按真实客户统计分类筛除。 */
    private Long level1TeamCount;
    /** L1 团队中至少有一笔已支付充值的客户人数，不按真实客户统计分类筛除。 */
    private Long level1EverDepositedCustomerCount;
    /** L2 推荐层级的团队人数，不按真实客户统计分类筛除。 */
    private Long level2TeamCount;
    /** L2 团队中至少有一笔已支付充值的客户人数，不按真实客户统计分类筛除。 */
    private Long level2EverDepositedCustomerCount;
    /** L3 推荐层级的团队人数，不按真实客户统计分类筛除。 */
    private Long level3TeamCount;
    /** L3 团队中至少有一笔已支付充值的客户人数，不按真实客户统计分类筛除。 */
    private Long level3EverDepositedCustomerCount;
}
