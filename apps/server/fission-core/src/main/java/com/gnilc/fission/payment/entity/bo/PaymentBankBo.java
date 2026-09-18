package com.gnilc.fission.payment.entity.bo;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;

/** 多个 Provider 共享的银行身份，路由代码单独归属于 Provider。 */
@Data
@TableName("nv_payment_bank")
public class PaymentBankBo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 支付银行 ID，独立于各 Provider 的银行路由代码。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 逻辑删除标记，零表示有效记录。 */
    private Integer del;

    /** 记录创建的 UTC 时间点。 */
    @TableField(fill = FieldFill.INSERT)
    private Instant createTime;

    /** 记录最近更新的 UTC 时间点；尚未更新时可为 {@code null}。 */
    @TableField(fill = FieldFill.UPDATE)
    private Instant updateTime;

    /** 银行展示名称，校验后保留原值。 */
    private String name;
    /** 服务端从银行名称删除 ASCII 空格并按 Locale.ROOT 大写得到的唯一合并标识。 */
    private String symbol;
    /** 是否允许客户新绑定账户或提交提现；不改写已有业务快照。 */
    private Boolean enabled;
}
