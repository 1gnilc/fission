package com.gnilc.novum.deposit.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.novum.deposit.DepositAmountRules;
import com.gnilc.novum.deposit.dao.DepositChannelDao;
import com.gnilc.novum.deposit.entity.bo.DepositChannelBo;
import com.gnilc.novum.deposit.entity.dto.DepositChannelDto;
import com.gnilc.novum.deposit.entity.vo.DepositChannelVo;
import com.gnilc.novum.deposit.service.DepositChannelService;
import com.gnilc.novum.utils.ClientBusinessStringRules;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.regex.Pattern;

/** Deposit Channel 管理服务实现。 */
@Service
public class DepositChannelServiceImpl
        extends ServiceImpl<DepositChannelDao, DepositChannelBo>
        implements DepositChannelService {
    private static final Pattern CONTROL_PATTERN = Pattern.compile("[\\p{Cc}\\p{Cf}]");

    private final I18nMessageService messages;

    public DepositChannelServiceImpl(I18nMessageService messages) {
        this.messages = messages;
    }

    @Transactional
    @Override
    public Long create(DepositChannelDto dto) {
        DepositChannelBo channel = validate(dto, null);
        Preconditions.checkArgument(StringUtils.isNotEmpty(channel.getSecret()),
                messages.get("system.deposit.channel.secret.required"));
        ensureUnique(channel, null);
        Preconditions.checkError(save(channel),
                messages.get("system.deposit.channel.save.failed"));
        return channel.getId();
    }

    @Transactional
    @Override
    public void update(Long channelId, DepositChannelDto dto) {
        Preconditions.checkArgument(channelId != null && channelId > 0,
                messages.get("system.deposit.channel.selection.required"));
        DepositChannelBo current = getById(channelId);
        Preconditions.checkCondition(current != null,
                messages.get("system.deposit.channel.notFound"));
        DepositChannelBo candidate = validate(dto, current);
        Preconditions.checkCondition(current.getCode().equals(candidate.getCode()),
                messages.get("system.deposit.channel.code.immutable"));
        ensureUnique(candidate, channelId);
        current.setTitle(candidate.getTitle());
        current.setName(candidate.getName());
        current.setGateway(candidate.getGateway());
        current.setMinAmount(candidate.getMinAmount());
        current.setMaxAmount(candidate.getMaxAmount());
        current.setStatus(candidate.getStatus());
        if (candidate.getSecret() != null) {
            current.setSecret(candidate.getSecret());
        }
        Preconditions.checkError(updateById(current),
                messages.get("system.deposit.channel.save.failed"));
    }

    @Transactional
    @Override
    public void remove(Long channelId) {
        Preconditions.checkArgument(channelId != null && channelId > 0,
                messages.get("system.deposit.channel.selection.required"));
        DepositChannelBo current = getById(channelId);
        Preconditions.checkCondition(current != null,
                messages.get("system.deposit.channel.notFound"));
        current.setName(current.getName() + "_del_" + current.getId());
        current.setCode(current.getCode() + "_del_" + current.getId());
        Preconditions.checkError(updateById(current) && removeById(channelId),
                messages.get("system.deposit.channel.remove.failed"));
    }

    @Override
    public List<DepositChannelVo> getList() {
        return list().stream().map(channel -> toVo(channel, false)).toList();
    }

    @Override
    public DepositChannelVo getDetail(Long channelId) {
        Preconditions.checkArgument(channelId != null && channelId > 0,
                messages.get("system.deposit.channel.selection.required"));
        DepositChannelBo channel = getById(channelId);
        Preconditions.checkCondition(channel != null,
                messages.get("system.deposit.channel.notFound"));
        return toVo(channel, true);
    }

    @Override
    public List<DepositChannelBo> listEnabled() {
        return list(Wrappers.<DepositChannelBo>lambdaQuery()
                .eq(DepositChannelBo::getStatus, true)
                .orderByAsc(DepositChannelBo::getId));
    }

    @Override
    public DepositChannelBo getAvailable(Long channelId, BigDecimal amount) {
        if (channelId == null || amount == null) {
            return null;
        }
        DepositChannelBo channel = getById(channelId);
        if (channel == null || !Boolean.TRUE.equals(channel.getStatus())
                || amount.compareTo(channel.getMinAmount()) < 0
                || amount.compareTo(channel.getMaxAmount()) > 0) {
            return null;
        }
        return channel;
    }

    private DepositChannelBo validate(DepositChannelDto dto, DepositChannelBo current) {
        Preconditions.checkArgument(dto != null,
                messages.get("system.deposit.channel.required"));
        DepositChannelBo channel = new DepositChannelBo();
        channel.setTitle(validateDisplay(dto.getTitle(),
                messages.get("system.deposit.channel.title.invalid")));
        channel.setName(validateDisplay(dto.getName(),
                messages.get("system.deposit.channel.name.invalid")));
        channel.setGateway(validateOpaque(dto.getGateway(), 2048,
                messages.get("system.deposit.channel.gateway.invalid")));
        channel.setCode(validateOpaque(dto.getCode(), 128,
                messages.get("system.deposit.channel.code.invalid")));
        channel.setSecret(validateSecret(dto.getSecret(), current));
        channel.setMinAmount(parseAmount(dto.getMinAmount(), true));
        channel.setMaxAmount(parseAmount(dto.getMaxAmount(), true));
        Preconditions.checkArgument(channel.getMaxAmount().compareTo(channel.getMinAmount()) >= 0,
                messages.get("system.deposit.channel.range.invalid"));
        Preconditions.checkArgument(dto.getStatus() != null,
                messages.get("system.deposit.channel.status.required"));
        channel.setStatus(dto.getStatus());
        return channel;
    }

    private void ensureUnique(DepositChannelBo channel, Long excludedId) {
        long nameCount = count(Wrappers.<DepositChannelBo>lambdaQuery()
                .eq(DepositChannelBo::getName, channel.getName())
                .ne(excludedId != null, DepositChannelBo::getId, excludedId));
        Preconditions.checkCondition(nameCount == 0,
                messages.get("system.deposit.channel.name.exists"));
        long identityCount = count(Wrappers.<DepositChannelBo>lambdaQuery()
                .eq(DepositChannelBo::getGateway, channel.getGateway())
                .eq(DepositChannelBo::getCode, channel.getCode())
                .ne(excludedId != null, DepositChannelBo::getId, excludedId));
        Preconditions.checkCondition(identityCount == 0,
                messages.get("system.deposit.channel.identity.exists"));
    }

    private String validateDisplay(String value, String message) {
        Preconditions.checkArgument(
                ClientBusinessStringRules.isCanonicalDisplayName(value, 100),
                message);
        return value;
    }

    private String validateOpaque(String value, int maxLength, String message) {
        Preconditions.checkArgument(value != null
                        && !value.isEmpty()
                        && value.codePointCount(0, value.length()) <= maxLength
                        && !ClientBusinessStringRules.hasBoundaryWhitespace(value)
                        && !CONTROL_PATTERN.matcher(value).find(),
                message);
        return value;
    }

    private String validateSecret(String value, DepositChannelBo current) {
        if (value == null && current != null) {
            return null;
        }
        Preconditions.checkArgument(value != null
                        && !value.isEmpty()
                        && value.codePointCount(0, value.length()) <= 4000
                        && !CONTROL_PATTERN.matcher(value).find(),
                messages.get("system.deposit.channel.secret.invalid"));
        return value;
    }

    private BigDecimal parseAmount(String value, boolean positive) {
        try {
            return DepositAmountRules.parse(value, positive);
        } catch (IllegalArgumentException exception) {
            throw new InvalidArgumentException(
                    messages.get("system.deposit.amount.invalid"), exception);
        }
    }

    private DepositChannelVo toVo(DepositChannelBo channel, boolean includeSecret) {
        DepositChannelVo result = new DepositChannelVo();
        result.setId(channel.getId());
        result.setCreateTime(channel.getCreateTime());
        result.setUpdateTime(channel.getUpdateTime());
        result.setTitle(channel.getTitle());
        result.setName(channel.getName());
        result.setGateway(channel.getGateway());
        result.setCode(channel.getCode());
        result.setSecret(includeSecret ? channel.getSecret() : null);
        result.setMinAmount(channel.getMinAmount().toPlainString());
        result.setMaxAmount(channel.getMaxAmount().toPlainString());
        result.setStatus(channel.getStatus());
        return result;
    }
}
