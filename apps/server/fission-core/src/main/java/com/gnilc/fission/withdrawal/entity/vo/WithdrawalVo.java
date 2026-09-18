package com.gnilc.fission.withdrawal.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.withdrawal.entity.enums.WithdrawalStatus;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * 管理员查看的提现记录与当前展示尝试；优先展示活动尝试，否则展示最近一次。 金额字段以 JSON 十进制字符串输出，至少保留两位小数，不使用指数记法；已有更多有效小数时完整保留，序列化不执行业务舍入。
 */
@Data
public class WithdrawalVo {
    /** 提现业务记录 ID。 */
    private Long id;
    /** 所属客户 ID。 */
    private Long customerId;
    /** 客户手机身份的国家电话区号，不含加号。 */
    private String dialCode;
    /** 客户手机身份中的本地号码。 */
    private String phone;
    /** 客户当前昵称。 */
    private String nickname;
    /** 活动代付尝试的通道 ID；无活动尝试时取最近一次，没有尝试时为 {@code null}。 */
    private Long paymentChannelId;
    /** 当前展示尝试的通道标题快照；没有尝试时为 {@code null}。 */
    private String channelTitle;
    /** 当前展示尝试使用的 Provider；没有尝试时为 {@code null}。 */
    private PaymentProvider provider;
    /** 当前展示尝试的 Provider 通道代码快照；不适用或没有尝试时为 {@code null}。 */
    private String providerChannelCode;
    /** 活动代付尝试交易号；无活动尝试时取最近一次，没有尝试时为 {@code null}。 */
    private String transactionNo;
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
    /** 管理员内部备注；未设置时为 {@code null}。 */
    private String remark;
    /** 当前展示尝试保存的脱敏错误信息；无错误或没有尝试时可为 {@code null}。 */
    private String errorMsg;
    /** 管理员最终终止提现的首次原因；未终止时为 {@code null}。 */
    private String terminationReason;
}
