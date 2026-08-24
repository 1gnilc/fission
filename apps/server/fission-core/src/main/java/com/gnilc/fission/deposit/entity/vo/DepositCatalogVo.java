package com.gnilc.fission.deposit.entity.vo;

import lombok.Data;

import java.util.List;

/** Mobile Deposit Amount 与 Channel catalog。 */
@Data
public class DepositCatalogVo {
    private List<Amount> amounts;

    @Data
    public static class Amount {
        private String amount;
        private String gift;
        private List<Channel> channels;
    }

    @Data
    public static class Channel {
        private Long id;
        private String title;
    }
}
