package com.gnilc.novum.deposit.service;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.novum.deposit.DepositAmountRules;
import com.gnilc.novum.deposit.entity.bo.DepositAmountOptionBo;
import com.gnilc.novum.deposit.entity.bo.DepositChannelBo;
import com.gnilc.novum.deposit.entity.vo.DepositCatalogVo;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** 构建 Customer 可选择的 Deposit catalog。 */
@Service
public class DepositCatalogService {
    private final DepositAmountOptionService amountOptions;
    private final DepositChannelService depositChannels;
    private final I18nMessageService messages;

    public DepositCatalogService(
            DepositAmountOptionService amountOptions,
            DepositChannelService depositChannels,
            I18nMessageService messages) {
        this.amountOptions = amountOptions;
        this.depositChannels = depositChannels;
        this.messages = messages;
    }

    public DepositCatalogVo getCatalog() {
        List<DepositChannelBo> enabledChannels = depositChannels.listEnabled();
        List<DepositCatalogVo.Amount> amounts = new ArrayList<>();
        for (DepositAmountOptionBo option : amountOptions.listAscending()) {
            List<DepositCatalogVo.Channel> channels = mapChannels(
                    enabledChannels, option.getAmount());
            if (channels.isEmpty()) {
                continue;
            }
            DepositCatalogVo.Amount amount = new DepositCatalogVo.Amount();
            amount.setAmount(option.getAmount().toPlainString());
            amount.setGift(option.getGift().toPlainString());
            amount.setChannels(channels);
            amounts.add(amount);
        }
        DepositCatalogVo result = new DepositCatalogVo();
        result.setAmounts(amounts);
        return result;
    }

    public List<DepositCatalogVo.Channel> getChannels(String amount) {
        BigDecimal parsed = parseAmount(amount);
        boolean availableOption = amountOptions.listAscending().stream()
                .anyMatch(option -> option.getAmount().compareTo(parsed) == 0);
        Preconditions.checkArgument(availableOption,
                messages.get("system.deposit.amount.unavailable"));
        List<DepositCatalogVo.Channel> channels = mapChannels(
                depositChannels.listEnabled(), parsed);
        Preconditions.checkCondition(!channels.isEmpty(),
                messages.get("system.deposit.channel.unavailable"));
        return channels;
    }

    private BigDecimal parseAmount(String value) {
        try {
            return DepositAmountRules.parse(value, true);
        } catch (IllegalArgumentException exception) {
            throw new InvalidArgumentException(
                    messages.get("system.deposit.amount.unavailable"), exception);
        }
    }

    private List<DepositCatalogVo.Channel> mapChannels(
            List<DepositChannelBo> channels,
            BigDecimal amount) {
        return channels.stream()
                .filter(channel -> amount.compareTo(channel.getMinAmount()) >= 0
                        && amount.compareTo(channel.getMaxAmount()) <= 0)
                .map(this::toChannel)
                .toList();
    }

    private DepositCatalogVo.Channel toChannel(DepositChannelBo channel) {
        DepositCatalogVo.Channel result = new DepositCatalogVo.Channel();
        result.setId(channel.getId());
        result.setTitle(channel.getTitle());
        return result;
    }
}
