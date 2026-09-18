package com.gnilc.fission.market.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import com.gnilc.fission.market.entity.enums.ProductOrderStatus;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** 当前客户的产品订单及实时推导的到期状态。 */
@Data
public class ProductOrderVo {
    /** 记录主键。 */
    private Long id;
    /** 收益产品订单的唯一业务编号。 */
    private String orderNo;
    /** 订单购买生效时间，使用 UTC 时间点。 */
    private Instant startTime;
    /** 订单到期的 UTC 时间点，按购买时工作时区的购买日加连续自然日周期后取当地零点；到达该时刻即不可领取收益。 */
    private Instant endTime;
    /** 该订单已成功领取工作收益的次数；不等于已经过的自然日数。 */
    private Integer completedDays;
    /** 购买时锁定的订单本金，单位为 NGN、两位小数，不属于可转出的收益余额。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal amount;
    /** 订单累计已产生收益，单位为 NGN、两位小数，不因收益转出减少。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal earnedAmount;
    /** 尚未转入客户可用余额的收益，单位为 NGN、两位小数，不包含订单本金。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal earningBalance;
    /** 最近一次领取的工作收益，单位为 NGN、两位小数；未领取时为零。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal lastEarning;
    /** 最近一次领取收益的工作日期，按当次工作配置时区确定；未领取时为空。 */
    private LocalDate lastEarningDate;
    /** 按查询时刻与到期时间计算：到期前为 IN_PROGRESS，到达或超过到期时间为 EXPIRED。 */
    private ProductOrderStatus status;
    /** 关联产品的当前展示信息，不是购买时的名称或图片快照。 */
    private ProductVo product;
    /** 记录创建时间，使用 UTC 时间点。 */
    private Instant createTime;
}
