package com.gnilc.fission.market.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/** 当前客户按产品汇总全部订单的收益及工作状态。 */
@Data
public class ProductCustomerSummaryVo {
    /** 收益产品主键。 */
    private Long productId;
    /** 当前客户该产品全部订单的未转出收益总额，单位为 NGN、两位小数，包含到期订单的剩余收益。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal earningBalance;
    /** 工作配置时区昨日的该产品工作收益流水合计，单位为 NGN、两位小数。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal yesterdayEarnings;
    /** 当前客户该产品全部订单的累计工作收益总额，单位为 NGN、两位小数。 对外以十进制字符串传输。 */
    @FormatBigDecimal
    private BigDecimal earnedAmount;
    /** 当前处于生效至到期半开区间内的该产品订单主键；没有进行中订单时为 null。 */
    private Long activeOrderId;
    /** 进行中订单的最近领取日期不早于配置时区今日时为 true；跨时区调整后也阻止日期回退重复领取。 */
    private Boolean workCompletedToday;
    /** 该产品收益余额大于零的订单列表，包含已到期订单，仅可转出收益。 */
    private List<ProductOrderBalanceVo> withdrawableOrders;
}
