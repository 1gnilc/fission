package com.gnilc.fission.withdrawal.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.withdrawal.entity.enums.WithdrawalStatus;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

/** 当前客户可见的提现收款人、金额及业务状态摘要。 金额字段以 JSON 十进制字符串输出，至少保留两位小数，不使用指数记法；已有更多有效小数时完整保留，序列化不执行业务舍入。 */
@Data
public class WithdrawalSummaryVo {
    /** 提现业务记录 ID。 */
    private Long id;
    /** 本次提现收款银行 ID；仅在允许的业务状态下由管理员审计变更。 */
    private Long paymentBankId;
    /** 本次提现收款户名快照，与客户保存账户分开维护。 */
    private String accountHolder;
    /** 本次提现完整收款账号快照，与客户保存账户分开维护。 */
    private String accountNumber;
    /** 本次提现收款银行名称快照。 */
    private String bankName;
    /** 提现申请全额，单位 NGN，正整数；提交时从可用余额一次性扣除。 */
    @FormatBigDecimal
    private BigDecimal amount;
    /** 提交时冻结的手续费，单位 NGN；申请金额乘费率后 HALF_UP 到整数。 */
    @FormatBigDecimal
    private BigDecimal fee;
    /** 提交时冻结的代付净额，单位 NGN，等于申请全额减手续费且必须为正整数。 */
    @FormatBigDecimal
    private BigDecimal netAmount;
    /** 提现业务状态，区别于单次代付尝试的支付交易状态。 */
    private WithdrawalStatus status;
    /** 提交提现申请的 UTC 时间点。 */
    private Instant createTime;
    /** 管理员通过或拒绝审核的 UTC 时间点；未审核时为 {@code null}。 */
    private Instant reviewTime;
    /** 代付成功结果应用的 UTC 时间点；尚未成功时为 {@code null}。 */
    private Instant paidTime;
    /** 管理员拒绝提现的原因；未拒绝时为 {@code null}。 */
    private String rejectionReason;
}
