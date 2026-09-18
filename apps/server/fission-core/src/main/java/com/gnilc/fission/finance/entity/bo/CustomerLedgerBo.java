package com.gnilc.fission.finance.entity.bo;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.gnilc.fission.finance.entity.enums.LedgerDirection;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;

/** 客户余额变动的持久化证据；余额快照为权威值，证据与余额更新在同一事务提交。 */
@Data
@TableName("nv_customer_ledger")
public class CustomerLedgerBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 客户余额流水 ID。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 余额变动证据创建的 UTC 时间点。 */
    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;

    /** 发生余额变化的客户 ID。 */
    private Long customerId;

    /** 本次余额变化的正数金额，单位 NGN、两位小数；加减方向由业务类型确定。 */
    private BigDecimal amount;

    /** 余额增加或减少的方向，必须与业务类型的规范方向一致。 */
    private LedgerDirection direction;

    /** 余额变动的业务类型。 */
    private LedgerType type;

    /**
     * 业务引用：充值、赠金及推荐奖励使用充值 ID，提现使用提现 ID，产品购买和收益转入使用产品流水 ID。
     * 注册赠金使用客户 ID，人工奖罚使用随机操作编号；不作为通用幂等键。
     */
    private String ref;

    /** 本次变动前的可用余额快照，单位 NGN、两位小数。 */
    private BigDecimal balanceBefore;

    /** 本次变动后的可用余额快照，单位 NGN、两位小数，与余额更新原子提交。 */
    private BigDecimal balanceAfter;

    /** 该笔余额变动的可选备注。 */
    private String remark;
}
