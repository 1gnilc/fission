package com.gnilc.fission.withdrawal.entity.bo;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.gnilc.fission.withdrawal.entity.enums.WithdrawalStatus;
import lombok.Data;
import lombok.ToString;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;

/** 客户提现请求及其金额和收款人资料；金额提交后冻结，收款人仅能在允许状态下经审计变更。 */
@Data
@TableName("nv_withdrawal")
public class WithdrawalBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 提现业务记录 ID。 */
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 提交提现申请的 UTC 时间点。 */
    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;
    /** 记录最近更新的 UTC 时间点；尚未更新时可为 {@code null}。 */
    @TableField(fill = FieldFill.UPDATE)
    private Instant updateTime;
    /** 所属客户 ID。 */
    private Long customerId;
    /** 本次提现收款银行 ID；仅在允许的业务状态下由管理员审计变更。 */
    private Long paymentBankId;
    /** 本次提现收款户名快照，与客户保存账户分开维护。 */
    private String accountHolder;

    /** 本次提现完整收款账号快照，与客户保存账户分开维护。 */
    @ToString.Exclude
    private String accountNumber;
    /** 本次提现收款银行名称快照。 */
    private String bankName;
    /** 提现申请全额，单位 NGN，正整数；提交时从可用余额一次性扣除。 */
    private BigDecimal amount;
    /** 提交时冻结的手续费，单位 NGN；申请金额乘费率后 HALF_UP 到整数。 */
    private BigDecimal fee;
    /** 提交时冻结的代付净额，单位 NGN，等于申请全额减手续费且必须为正整数。 */
    private BigDecimal netAmount;
    /** 提现业务状态，区别于单次代付尝试的支付交易状态。 */
    private WithdrawalStatus status;
    /** 管理员通过或拒绝审核的 UTC 时间点；未审核时为 {@code null}。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Instant reviewTime;
    /** 代付成功结果应用的 UTC 时间点；尚未成功时为 {@code null}。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Instant paidTime;
    /** 管理员拒绝提现的原因；未拒绝时为 {@code null}。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String rejectionReason;
    /** 管理员内部备注；可通过传入 {@code null} 清空。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String remark;
    /** 管理员最终终止提现时记录的原因；终止后保留首次原因，其他状态为 {@code null}。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String terminationReason;
}
