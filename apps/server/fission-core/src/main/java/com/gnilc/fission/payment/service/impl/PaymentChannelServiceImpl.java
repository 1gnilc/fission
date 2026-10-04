package com.gnilc.fission.payment.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.payment.dao.PaymentChannelDao;
import com.gnilc.fission.payment.entity.bo.PaymentChannelBo;
import com.gnilc.fission.payment.entity.dto.PaymentChannelDto;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.entity.vo.PaymentChannelVo;
import com.gnilc.fission.payment.service.PaymentChannelService;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategyRegistry;
import com.gnilc.fission.utils.ClientBusinessStringRules;
import com.gnilc.fission.utils.FinancialAmountRules;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

@Service
public class PaymentChannelServiceImpl
        extends ServiceImpl<PaymentChannelDao, PaymentChannelBo>
        implements PaymentChannelService {
    private static final int CONFIGURATION_MAX_LENGTH = 512;

    private final I18nMessageService i18nMessageService;
    private final PaymentChannelStrategyRegistry strategyRegistry;

    public PaymentChannelServiceImpl(
            I18nMessageService i18nMessageService,
            PaymentChannelStrategyRegistry strategyRegistry) {
        this.i18nMessageService = i18nMessageService;
        this.strategyRegistry = strategyRegistry;
    }

    @Override
    @Transactional
    public Long create(PaymentChannelDto dto) {
        PaymentChannelBo channel = validate(dto, null);
        ensureUnique(channel, null);
        Preconditions.checkError(save(channel),
                i18nMessageService.get(
                        "system.payment.channel.save.failed"));
        return channel.getId();
    }

    @Override
    @Transactional
    public void update(Long id, PaymentChannelDto dto) {
        PaymentChannelBo current = require(id);
        PaymentChannelBo candidate = validate(dto, current);
        Preconditions.checkArgument(current.getProvider() == candidate.getProvider()
                        && Objects.equals(current.getAppId(), candidate.getAppId()),
                i18nMessageService.get("system.payment.channel.identity.immutable"));
        ensureUnique(candidate, id);
        current.setTitle(candidate.getTitle());
        current.setCollectionChannelCode(candidate.getCollectionChannelCode());
        current.setTransferChannelCode(candidate.getTransferChannelCode());
        current.setMchId(candidate.getMchId());
        current.setAppId(candidate.getAppId());
        current.setCollectionOrderQuerySecret(
                candidate.getCollectionOrderQuerySecret());
        current.setTransferOrderQuerySecret(
                candidate.getTransferOrderQuerySecret());
        current.setMchBalanceQuerySecret(
                candidate.getMchBalanceQuerySecret());
        current.setBankListQuerySecret(candidate.getBankListQuerySecret());
        current.setPriority(candidate.getPriority());
        current.setEnabled(candidate.getEnabled());
        if (candidate.getCollectionSecret() != null) {
            current.setCollectionSecret(candidate.getCollectionSecret());
        }
        if (candidate.getTransferSecret() != null) {
            current.setTransferSecret(candidate.getTransferSecret());
        }
        Preconditions.checkError(updateById(current),
                i18nMessageService.get(
                        "system.payment.channel.save.failed"));
    }

    @Override
    public List<PaymentChannelVo> getList() {
        return lambdaQuery()
                .orderByDesc(PaymentChannelBo::getPriority)
                .orderByAsc(PaymentChannelBo::getId)
                .list()
                .stream().map(this::toVo).toList();
    }

    @Override
    public PaymentChannelVo getDetail(Long id) {
        return toVo(require(id));
    }

    @Override
    public List<PaymentChannelBo> listEnabled() {
        return lambdaQuery()
                .eq(PaymentChannelBo::getEnabled, true)
                .orderByDesc(PaymentChannelBo::getPriority)
                .orderByAsc(PaymentChannelBo::getId)
                .list();
    }

    @Override
    public PaymentChannelBo getEnabled(Long id) {
        return id == null ? null : lambdaQuery()
                .eq(PaymentChannelBo::getId, id)
                .eq(PaymentChannelBo::getEnabled, true)
                .one();
    }

    @Override
    public PaymentChannelBo getForQuery(Long id) {
        return require(id);
    }

    @Override
    @Transactional
    public void updateAvailableBalance(
            Long id,
            BigDecimal availableBalance) {
        Preconditions.checkArgument(availableBalance != null
                        && availableBalance.signum() >= 0
                        && FinancialAmountRules.hasAtMostStorageScale(
                                availableBalance),
                i18nMessageService.get("system.payment.channel.balance.invalid"));
        PaymentChannelBo channel = require(id);
        channel.setAvailableBalance(
                FinancialAmountRules.normalizeStorage(availableBalance));
        Preconditions.checkError(updateById(channel),
                i18nMessageService.get(
                        "system.payment.channel.save.failed"));
    }

    private PaymentChannelBo validate(PaymentChannelDto dto, PaymentChannelBo current) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.payment.channel.required"));
        PaymentChannelBo channel = new PaymentChannelBo();
        Preconditions.checkArgument(
                ClientBusinessStringRules.isCanonicalDisplayName(dto.getTitle(), 100),
                i18nMessageService.get("system.payment.channel.title.invalid"));
        channel.setTitle(dto.getTitle());
        Preconditions.checkArgument(dto.getProvider() != null,
                i18nMessageService.get(
                        "system.payment.channel.provider.invalid"));
        Preconditions.checkArgument(strategyRegistry.supports(dto.getProvider()),
                i18nMessageService.get("system.payment.channel.provider.invalid"));
        channel.setProvider(dto.getProvider());
        if (dto.getProvider() == PaymentProvider.SHPAY || dto.getProvider() == PaymentProvider.XINGQIUPAY) {
            Preconditions.checkArgument(dto.getCollectionChannelCode() == null && dto.getTransferChannelCode() == null,
                    i18nMessageService.get("system.payment.channel.value.invalid"));
            channel.setCollectionChannelCode(null);
            channel.setTransferChannelCode(null);
            channel.setAppId(dto.getProvider() == PaymentProvider.SHPAY
                    ? positiveLongIdentifier(dto.getAppId()) : required(dto.getAppId(), 191));
        } else if (dto.getProvider() == PaymentProvider.ALLPAY) {
            Preconditions.checkArgument(dto.getCollectionChannelCode() == null
                            && dto.getTransferChannelCode() == null && dto.getAppId() == null,
                    i18nMessageService.get("system.payment.channel.value.invalid"));
        } else {
            channel.setCollectionChannelCode(required(dto.getCollectionChannelCode(), 191));
            channel.setTransferChannelCode(required(dto.getTransferChannelCode(), 191));
            Preconditions.checkArgument(dto.getAppId() == null,
                    i18nMessageService.get("system.payment.channel.value.invalid"));
            channel.setAppId(null);
        }
        channel.setMchId(dto.getProvider() == PaymentProvider.SHPAY
                ? positiveLongIdentifier(dto.getMchId())
                : required(dto.getMchId(), 191));
        channel.setCollectionSecret(secret(
                dto.getCollectionSecret(),
                current,
                "system.payment.channel.collectionSecret.invalid"));
        channel.setTransferSecret(secret(
                dto.getTransferSecret(),
                current,
                "system.payment.channel.transferSecret.invalid"));
        channel.setCollectionOrderQuerySecret(querySecret(
                dto.getCollectionOrderQuerySecret(),
                current == null ? null : current.getCollectionOrderQuerySecret(),
                "system.payment.channel.collectionOrderQuery.secret.invalid"));
        channel.setTransferOrderQuerySecret(querySecret(
                dto.getTransferOrderQuerySecret(),
                current == null ? null : current.getTransferOrderQuerySecret(),
                "system.payment.channel.transferOrderQuery.secret.invalid"));
        channel.setMchBalanceQuerySecret(querySecret(
                dto.getMchBalanceQuerySecret(),
                current == null ? null : current.getMchBalanceQuerySecret(),
                "system.payment.channel.mchBalanceQuery.secret.invalid"));
        channel.setBankListQuerySecret(querySecret(
                dto.getBankListQuerySecret(),
                current == null ? null : current.getBankListQuerySecret(),
                "system.payment.channel.bankListQuery.secret.invalid"));
        Integer priority = dto.getPriority() == null ? 0 : dto.getPriority();
        Preconditions.checkArgument(priority.compareTo(0) >= 0,
                i18nMessageService.get("system.payment.channel.value.invalid"));
        channel.setPriority(priority);
        Preconditions.checkArgument(dto.getEnabled() != null,
                i18nMessageService.get(
                        "system.payment.channel.enabled.required"));
        channel.setEnabled(dto.getEnabled());
        return channel;
    }

    private String secret(
            String value,
            PaymentChannelBo current,
            String messageKey) {
        if (current != null && StringUtils.isBlank(value)) {
            return null;
        }
        return required(value, CONFIGURATION_MAX_LENGTH, messageKey);
    }

    private String querySecret(String suppliedSecret, String currentSecret, String messageKey) {
        if (StringUtils.isBlank(suppliedSecret)) {
            return currentSecret;
        }
        return required(suppliedSecret, CONFIGURATION_MAX_LENGTH, messageKey);
    }

    private String required(String value, int maxLength) {
        return required(
                value,
                maxLength,
                "system.payment.channel.value.invalid");
    }

    private String required(
            String value,
            int maxLength,
            String messageKey) {
        Preconditions.checkArgument(StringUtils.isNotEmpty(value)
                        && value.codePointCount(0, value.length()) <= maxLength
                        && !ClientBusinessStringRules.hasBoundaryWhitespace(value),
                i18nMessageService.get(messageKey));
        return value;
    }

    private String positiveLongIdentifier(String value) {
        String identifier = required(value, 191);
        try {
            long parsed = Long.parseLong(identifier);
            Preconditions.checkArgument(parsed > 0
                            && Long.toString(parsed).equals(identifier),
                    i18nMessageService.get("system.payment.channel.value.invalid"));
            return identifier;
        } catch (NumberFormatException exception) {
            throw new InvalidArgumentException(
                    i18nMessageService.get("system.payment.channel.value.invalid"), exception);
        }
    }

    private void ensureUnique(PaymentChannelBo channel, Long excludedId) {
        LambdaQueryWrapper<PaymentChannelBo> query =
                Wrappers.<PaymentChannelBo>lambdaQuery()
                .eq(PaymentChannelBo::getProvider, channel.getProvider())
                .ne(excludedId != null, PaymentChannelBo::getId, excludedId);
        if (channel.getProvider() == PaymentProvider.SHPAY || channel.getProvider() == PaymentProvider.XINGQIUPAY) {
            query.eq(PaymentChannelBo::getAppId, channel.getAppId());
        } else if (channel.getProvider() == PaymentProvider.ALLPAY) {
            query.eq(PaymentChannelBo::getMchId, channel.getMchId());
        } else {
            query.eq(PaymentChannelBo::getCollectionChannelCode, channel.getCollectionChannelCode())
                    .eq(PaymentChannelBo::getTransferChannelCode, channel.getTransferChannelCode());
        }
        long count = count(query);
        Preconditions.checkCondition(count == 0,
                i18nMessageService.get(
                        "system.payment.channel.identity.exists"));
    }

    private PaymentChannelBo require(Long id) {
        Preconditions.checkArgument(id != null && id > 0,
                i18nMessageService.get("system.payment.channel.notFound"));
        PaymentChannelBo channel = getById(id);
        Preconditions.checkCondition(channel != null,
                i18nMessageService.get("system.payment.channel.notFound"));
        return channel;
    }

    private PaymentChannelVo toVo(PaymentChannelBo channel) {
        PaymentChannelVo result = new PaymentChannelVo();
        result.setId(channel.getId());
        result.setTitle(channel.getTitle());
        result.setProvider(channel.getProvider());
        result.setCollectionChannelCode(channel.getCollectionChannelCode());
        result.setTransferChannelCode(channel.getTransferChannelCode());
        result.setMchId(channel.getMchId());
        result.setAppId(channel.getAppId());
        result.setPriority(channel.getPriority());
        result.setEnabled(channel.getEnabled());
        result.setAvailableBalance(channel.getAvailableBalance());
        return result;
    }

}
