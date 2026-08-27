package com.gnilc.fission.deposit.entity.vo;

import com.gnilc.common.jackson.FormatBigDecimal;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/** Mobile Deposit Amount 与 Channel catalog。 */
@Data
public class DepositCatalogVo {
    private List<Amount> amounts;

    @Data
    public static class Amount {
        @FormatBigDecimal
        private BigDecimal amount;
        @FormatBigDecimal
        private BigDecimal gift;
        private List<Channel> channels;
    }

    @Data
    public static class Channel {
        private Long id;
        private String title;
    }
}
