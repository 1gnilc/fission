package com.gnilc.fission.withdrawal.entity.dto;

import com.gnilc.common.utils.PageParams;
import com.gnilc.fission.withdrawal.entity.enums.WithdrawalStatus;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.Instant;

/** 管理员查询提现完整记录的分页条件。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class WithdrawalQueryDto extends PageParams {
    /** 任一次所属代付尝试的交易号精确筛选，不只匹配当前尝试；为 {@code null} 或空字符串时不限制。 */
    private String transactionNo;
    /** 客户国家电话区号精确筛选；与本地号码同时提供或同时省略。 */
    private String dialCode;
    /** 客户本地号码精确筛选；与国家电话区号同时提供或同时省略。 */
    private String phone;
    /** 可选的提现业务状态筛选。 */
    private WithdrawalStatus status;
    /** 申请全额下限，单位 NGN，非负整数，包含边界。 */
    private BigDecimal amountMin;
    /** 申请全额上限，单位 NGN，非负整数，包含边界且不得小于下限。 */
    private BigDecimal amountMax;
    /** 申请时间下限，UTC 时间点，包含边界。 */
    private Instant appliedFrom;
    /** 申请时间上限，UTC 时间点，包含边界且不得早于下限。 */
    private Instant appliedTo;
    /** 审核时间下限，UTC 时间点，包含边界。 */
    private Instant reviewedFrom;
    /** 审核时间上限，UTC 时间点，包含边界且不得早于下限。 */
    private Instant reviewedTo;
    /** 代付成功时间下限，UTC 时间点，包含边界。 */
    private Instant paidFrom;
    /** 代付成功时间上限，UTC 时间点，包含边界且不得早于下限。 */
    private Instant paidTo;
}
