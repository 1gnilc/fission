package com.gnilc.fission.deposit.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/** 客户可选充值金额及其当前可用支付通道目录。 */
@Data
public class DepositCatalogVo {
    /** 按金额升序排列的选项；没有可用通道的选项不返回。 */
    private List<Amount> amounts;

    /** 一个可选充值本金、赠金及可用通道集合。 金额字段以 JSON 十进制字符串输出，至少保留两位小数，不使用指数记法；已有更多有效小数时完整保留，序列化不执行业务舍入。 */
    @Data
    public static class Amount {
        /** 可选充值本金，单位 NGN，正数且最多两位有效小数。 */
        @FormatBigDecimal
        private BigDecimal amount;
        /** 该金额选项对应的赠金，单位 NGN，非负且最多两位有效小数。 */
        @FormatBigDecimal
        private BigDecimal gift;
        /** 当前已启用且可供该金额选择的支付通道，顺序沿用通道优先级。 */
        private List<Channel> channels;
    }

    /** 充值目录中的支付通道摘要。 */
    @Data
    public static class Channel {
        /** 支付通道 ID，用于发起充值时选择通道。 */
        private Long id;
        /** 当前支付通道展示标题。 */
        private String title;
    }
}
