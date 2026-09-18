package com.gnilc.fission.deposit.service;

import com.gnilc.common.utils.DecimalUtils;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.deposit.entity.bo.DepositAmountOptionBo;
import com.gnilc.fission.deposit.entity.vo.DepositCatalogVo;
import com.gnilc.fission.payment.entity.bo.PaymentChannelBo;
import com.gnilc.fission.payment.service.PaymentChannelService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** 构建 Customer 可选择的 Deposit catalog。 */
@Service
public class DepositCatalogService {
    private final DepositAmountOptionService depositAmountOptionService;
    private final PaymentChannelService paymentChannelService;
    private final I18nMessageService i18nMessageService;

    public DepositCatalogService(
            DepositAmountOptionService depositAmountOptionService,
            PaymentChannelService paymentChannelService,
            I18nMessageService i18nMessageService) {
        this.depositAmountOptionService = depositAmountOptionService;
        this.paymentChannelService = paymentChannelService;
        this.i18nMessageService = i18nMessageService;
    }

    /** 按当前金额选项与启用通道生成充值目录；没有可用通道的金额选项不向客户展示。 */
    public DepositCatalogVo getCatalog() {
        List<PaymentChannelBo> enabledChannels = paymentChannelService.listEnabled();
        List<DepositCatalogVo.Amount> amounts = new ArrayList<>();
        for (DepositAmountOptionBo option : depositAmountOptionService.listAscending()) {
            List<DepositCatalogVo.Channel> channels = mapChannels(enabledChannels);
            if (channels.isEmpty()) {
                continue;
            }
            DepositCatalogVo.Amount amount = new DepositCatalogVo.Amount();
            amount.setAmount(option.getAmount());
            amount.setGift(option.getGift());
            amount.setChannels(channels);
            amounts.add(amount);
        }
        DepositCatalogVo result = new DepositCatalogVo();
        result.setAmounts(amounts);
        return result;
    }

    public List<DepositCatalogVo.Channel> getChannels(String amount) {
        BigDecimal parsed = parseAmount(amount);
        boolean availableOption = depositAmountOptionService.listAscending().stream()
                .anyMatch(option -> option.getAmount().compareTo(parsed) == 0);
        Preconditions.checkArgument(availableOption,
                i18nMessageService.get("system.deposit.amount.unavailable"));
        List<DepositCatalogVo.Channel> channels = mapChannels(
                paymentChannelService.listEnabled());
        Preconditions.checkCondition(!channels.isEmpty(),
                i18nMessageService.get("system.deposit.paymentChannel.unavailable"));
        return channels;
    }

    private BigDecimal parseAmount(String value) {
        try {
            if (value == null || !value.matches("(?:0|[1-9][0-9]{0,16})(?:\\.[0-9]+)?")) {
                throw new IllegalArgumentException("Invalid Deposit amount");
            }
            BigDecimal amount = new BigDecimal(value);
            if (amount.signum() <= 0 || !DecimalUtils.hasAtMostDecimalPlaces(amount)) {
                throw new IllegalArgumentException("Invalid Deposit amount");
            }
            return amount;
        } catch (IllegalArgumentException exception) {
            throw new InvalidArgumentException(
                    i18nMessageService.get("system.deposit.amount.unavailable"), exception);
        }
    }

    private List<DepositCatalogVo.Channel> mapChannels(
            List<PaymentChannelBo> channels) {
        return channels.stream()
                .map(this::toChannel)
                .toList();
    }

    private DepositCatalogVo.Channel toChannel(PaymentChannelBo channel) {
        DepositCatalogVo.Channel result = new DepositCatalogVo.Channel();
        result.setId(channel.getId());
        result.setTitle(channel.getTitle());
        return result;
    }
}
