package com.gnilc.fission.market.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.market.entity.enums.ProductLedgerType;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** 当前客户可见的产品订单流水及关联产品当前信息。 */
@Data
public class ProductLedgerVo {
    /** 记录主键。 */
    private Long id;
    /** 客户收益产品订单主键。 */
    private Long orderId;
    /** 收益产品订单的唯一业务编号。 */
    private String orderNo;
    /** 记录流水时的产品等级，与推荐层级不同。 */
    private Integer level;
    /** 订单资金事件类型：本金转入、工作收益或收益转出。 */
    private ProductLedgerType type;
    /** 该事件的正数金额，单位为 NGN、两位小数；资金方向由流水类型表达，不使用负号。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal amount;
    /** 收益所属的工作配置时区日历日；仅工作收益流水有值，本金转入和收益转出时为空。 */
    private LocalDate workDate;
    /** 记录创建时间，使用 UTC 时间点。 */
    private Instant createTime;
    /** 关联产品的当前展示信息，不是购买时的名称或图片快照。 */
    private ProductVo product;
}
