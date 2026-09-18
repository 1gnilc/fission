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
import java.net.URI;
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
                        && Objects.equals(current.getProviderChannelCode(),
                        candidate.getProviderChannelCode())
                        && Objects.equals(current.getAppId(), candidate.getAppId()),
                i18nMessageService.get("system.payment.channel.identity.immutable"));
        ensureUnique(candidate, id);
        current.setTitle(candidate.getTitle());
        current.setMchId(candidate.getMchId());
        current.setAppId(candidate.getAppId());
        current.setCollectionEndpoint(candidate.getCollectionEndpoint());
        current.setTransferEndpoint(candidate.getTransferEndpoint());
        current.setCollectionOrderQueryEndpoint(
                candidate.getCollectionOrderQueryEndpoint());
        current.setCollectionOrderQuerySecret(
                candidate.getCollectionOrderQuerySecret());
        current.setTransferOrderQueryEndpoint(
                candidate.getTransferOrderQueryEndpoint());
        current.setTransferOrderQuerySecret(
                candidate.getTransferOrderQuerySecret());
        current.setMchBalanceQueryEndpoint(
                candidate.getMchBalanceQueryEndpoint());
        current.setMchBalanceQuerySecret(
                candidate.getMchBalanceQuerySecret());
        current.setBankListQueryEndpoint(candidate.getBankListQueryEndpoint());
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
        if (dto.getProvider() == PaymentProvider.SHPAY) {
            Preconditions.checkArgument(dto.getProviderChannelCode() == null,
                    i18nMessageService.get("system.payment.channel.value.invalid"));
            channel.setProviderChannelCode(null);
            channel.setAppId(positiveLongIdentifier(dto.getAppId()));
        } else {
            channel.setProviderChannelCode(required(
                    dto.getProviderChannelCode(), 191));
            Preconditions.checkArgument(dto.getAppId() == null,
                    i18nMessageService.get("system.payment.channel.value.invalid"));
            channel.setAppId(null);
        }
        channel.setMchId(dto.getProvider() == PaymentProvider.SHPAY
                ? positiveLongIdentifier(dto.getMchId())
                : required(dto.getMchId(), 191));
        channel.setCollectionEndpoint(endpoint(dto.getCollectionEndpoint()));
        channel.setTransferEndpoint(endpoint(dto.getTransferEndpoint()));
        channel.setCollectionSecret(secret(
                dto.getCollectionSecret(),
                current,
                "system.payment.channel.collectionSecret.invalid"));
        channel.setTransferSecret(secret(
                dto.getTransferSecret(),
                current,
                "system.payment.channel.transferSecret.invalid"));
        String collectionOrderQueryEndpoint = optionalQueryEndpoint(
                dto.getCollectionOrderQueryEndpoint(),
                "system.payment.channel.collectionOrderQuery.endpoint.invalid");
        channel.setCollectionOrderQueryEndpoint(collectionOrderQueryEndpoint);
        channel.setCollectionOrderQuerySecret(querySecret(
                collectionOrderQueryEndpoint,
                dto.getCollectionOrderQuerySecret(),
                current == null ? null : current.getCollectionOrderQueryEndpoint(),
                current == null ? null : current.getCollectionOrderQuerySecret(),
                "system.payment.channel.collectionOrderQuery.endpoint.invalid",
                "system.payment.channel.collectionOrderQuery.secret.invalid"));
        String transferOrderQueryEndpoint = optionalQueryEndpoint(
                dto.getTransferOrderQueryEndpoint(),
                "system.payment.channel.transferOrderQuery.endpoint.invalid");
        channel.setTransferOrderQueryEndpoint(transferOrderQueryEndpoint);
        channel.setTransferOrderQuerySecret(querySecret(
                transferOrderQueryEndpoint,
                dto.getTransferOrderQuerySecret(),
                current == null ? null : current.getTransferOrderQueryEndpoint(),
                current == null ? null : current.getTransferOrderQuerySecret(),
                "system.payment.channel.transferOrderQuery.endpoint.invalid",
                "system.payment.channel.transferOrderQuery.secret.invalid"));
        String mchBalanceQueryEndpoint = optionalQueryEndpoint(
                dto.getMchBalanceQueryEndpoint(),
                "system.payment.channel.mchBalanceQuery.endpoint.invalid");
        channel.setMchBalanceQueryEndpoint(mchBalanceQueryEndpoint);
        channel.setMchBalanceQuerySecret(querySecret(
                mchBalanceQueryEndpoint,
                dto.getMchBalanceQuerySecret(),
                current == null ? null : current.getMchBalanceQueryEndpoint(),
                current == null ? null : current.getMchBalanceQuerySecret(),
                "system.payment.channel.mchBalanceQuery.endpoint.invalid",
                "system.payment.channel.mchBalanceQuery.secret.invalid"));
        String bankListQueryEndpoint = optionalQueryEndpoint(
                dto.getBankListQueryEndpoint(),
                "system.payment.channel.bankListQuery.endpoint.invalid");
        channel.setBankListQueryEndpoint(bankListQueryEndpoint);
        channel.setBankListQuerySecret(querySecret(
                bankListQueryEndpoint, dto.getBankListQuerySecret(),
                current == null ? null : current.getBankListQueryEndpoint(),
                current == null ? null : current.getBankListQuerySecret(),
                "system.payment.channel.bankListQuery.endpoint.invalid",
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

    private URI parse(String value, String messageKey) {
        try {
            return URI.create(value);
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException(
                    i18nMessageService.get(messageKey),
                    exception);
        }
    }

    private String endpoint(String value) {
        return endpoint(
                value,
                CONFIGURATION_MAX_LENGTH,
                "system.payment.channel.endpoint.invalid");
    }

    private String endpoint(
            String value,
            int maxLength,
            String messageKey) {
        URI uri = parse(required(value, maxLength, messageKey), messageKey);
        Preconditions.checkArgument(uri.isAbsolute()
                        && "https".equalsIgnoreCase(uri.getScheme())
                        && uri.getHost() != null
                        && uri.getUserInfo() == null,
                i18nMessageService.get(messageKey));
        return uri.toString();
    }

    private String optionalQueryEndpoint(String value, String messageKey) {
        return value == null ? null : endpoint(
                value, CONFIGURATION_MAX_LENGTH, messageKey);
    }

    private String querySecret(
            String endpoint,
            String suppliedSecret,
            String currentEndpoint,
            String currentSecret,
            String endpointMessageKey,
            String secretMessageKey) {
        if (endpoint == null) {
            Preconditions.checkArgument(StringUtils.isBlank(suppliedSecret),
                    i18nMessageService.get(endpointMessageKey));
            return null;
        }
        if (StringUtils.isBlank(suppliedSecret)) {
            Preconditions.checkArgument(
                    currentEndpoint != null && currentSecret != null,
                    i18nMessageService.get(secretMessageKey));
            return currentSecret;
        }
        return required(
                suppliedSecret, CONFIGURATION_MAX_LENGTH, secretMessageKey);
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
        if (channel.getProvider() == PaymentProvider.SHPAY) {
            query.eq(PaymentChannelBo::getAppId, channel.getAppId());
        } else {
            query.eq(PaymentChannelBo::getProviderChannelCode,
                    channel.getProviderChannelCode());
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
        result.setProviderChannelCode(channel.getProviderChannelCode());
        result.setMchId(channel.getMchId());
        result.setAppId(channel.getAppId());
        result.setCollectionEndpoint(channel.getCollectionEndpoint());
        result.setTransferEndpoint(channel.getTransferEndpoint());
        result.setCollectionOrderQueryEndpoint(
                channel.getCollectionOrderQueryEndpoint());
        result.setTransferOrderQueryEndpoint(
                channel.getTransferOrderQueryEndpoint());
        result.setMchBalanceQueryEndpoint(
                channel.getMchBalanceQueryEndpoint());
        result.setBankListQueryEndpoint(channel.getBankListQueryEndpoint());
        result.setPriority(channel.getPriority());
        result.setEnabled(channel.getEnabled());
        result.setAvailableBalance(channel.getAvailableBalance());
        return result;
    }

}
