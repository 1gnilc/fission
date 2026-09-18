package com.gnilc.fission.finance.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.finance.entity.enums.LedgerDirection;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * 管理员查看的余额流水，包含客户身份、业务引用及前后余额。 金额字段以 JSON 十进制字符串输出，至少保留两位小数，不使用指数记法；已有更多有效小数时完整保留，序列化不执行业务舍入。
 */
@Data
public class CustomerLedgerVo {
    /** 客户余额流水 ID。 */
    private Long id;
    /** 发生余额变化的客户 ID。 */
    private Long customerId;
    /** 客户手机身份的国家电话区号，不含加号。 */
    private String dialCode;
    /** 客户手机身份中的本地号码。 */
    private String phone;
    /** 客户当前昵称。 */
    private String nickname;
    /** 余额变动的业务类型。 */
    private LedgerType type;
    /** 余额增加或减少的方向，必须与业务类型的规范方向一致。 */
    private LedgerDirection direction;
    /** 本次余额变化的正数金额，单位 NGN、两位小数；加减方向由业务类型确定。 */
    @FormatBigDecimal
    private BigDecimal amount;
    /**
     * 业务引用：充值、赠金及推荐奖励使用充值 ID，提现使用提现 ID，产品购买和收益转入使用产品流水 ID。
     * 注册赠金使用客户 ID，人工奖罚使用随机操作编号；不作为通用幂等键。
     */
    private String ref;
    /** 本次变动前的可用余额快照，单位 NGN、两位小数。 */
    @FormatBigDecimal
    private BigDecimal balanceBefore;
    /** 本次变动后的可用余额快照，单位 NGN、两位小数，与余额更新原子提交。 */
    @FormatBigDecimal
    private BigDecimal balanceAfter;
    /** 该笔余额变动的可选备注。 */
    private String remark;
    /** 余额变动证据创建的 UTC 时间点。 */
    private Instant createTime;
}
