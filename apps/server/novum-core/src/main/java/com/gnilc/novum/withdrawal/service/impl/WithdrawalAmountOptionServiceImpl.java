package com.gnilc.novum.withdrawal.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.novum.setting.service.SettingService;
import com.gnilc.novum.setting.service.WithdrawalSettings;
import com.gnilc.novum.withdrawal.WithdrawalAmountRules;
import com.gnilc.novum.withdrawal.dao.WithdrawalAmountOptionDao;
import com.gnilc.novum.withdrawal.entity.bo.WithdrawalAmountOptionBo;
import com.gnilc.novum.withdrawal.entity.dto.WithdrawalAmountOptionDto;
import com.gnilc.novum.withdrawal.entity.vo.WithdrawalAmountOptionVo;
import com.gnilc.novum.withdrawal.service.WithdrawalAmountOptionService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/** Withdrawal Amount Option 管理服务实现。 */
@Service
public class WithdrawalAmountOptionServiceImpl
        extends ServiceImpl<WithdrawalAmountOptionDao, WithdrawalAmountOptionBo>
        implements WithdrawalAmountOptionService {
    private final SettingService settings;
    private final I18nMessageService messages;

    public WithdrawalAmountOptionServiceImpl(
            SettingService settings,
            I18nMessageService messages) {
        this.settings = settings;
        this.messages = messages;
    }

    @Transactional
    @Override
    public Long create(WithdrawalAmountOptionDto dto) {
        WithdrawalAmountOptionBo option = validate(dto);
        ensureUnique(option.getAmount(), null);
        Preconditions.checkError(save(option),
                messages.get("system.withdrawal.amountOption.save.failed"));
        return option.getId();
    }

    @Transactional
    @Override
    public void update(Long optionId, WithdrawalAmountOptionDto dto) {
        validateId(optionId);
        WithdrawalAmountOptionBo current = getById(optionId);
        Preconditions.checkCondition(current != null,
                messages.get("system.withdrawal.amountOption.notFound"));
        WithdrawalAmountOptionBo candidate = validate(dto);
        ensureUnique(candidate.getAmount(), optionId);
        current.setAmount(candidate.getAmount());
        Preconditions.checkError(updateById(current),
                messages.get("system.withdrawal.amountOption.save.failed"));
    }

    @Transactional
    @Override
    public void remove(Long optionId) {
        validateId(optionId);
        Preconditions.checkCondition(getById(optionId) != null,
                messages.get("system.withdrawal.amountOption.notFound"));
        Preconditions.checkError(removeById(optionId),
                messages.get("system.withdrawal.amountOption.remove.failed"));
    }

    @Override
    public List<WithdrawalAmountOptionVo> getList() {
        return list(Wrappers.<WithdrawalAmountOptionBo>lambdaQuery()
                .orderByAsc(WithdrawalAmountOptionBo::getAmount)
                .orderByAsc(WithdrawalAmountOptionBo::getId))
                .stream().map(this::toVo).toList();
    }

    @Override
    public WithdrawalAmountOptionBo getByAmount(BigDecimal amount) {
        if (amount == null) {
            return null;
        }
        return getOne(Wrappers.<WithdrawalAmountOptionBo>lambdaQuery()
                .eq(WithdrawalAmountOptionBo::getAmount, amount));
    }

    private WithdrawalAmountOptionBo validate(WithdrawalAmountOptionDto dto) {
        Preconditions.checkArgument(dto != null,
                messages.get("system.withdrawal.amountOption.required"));
        BigDecimal amount;
        try {
            amount = WithdrawalAmountRules.parse(dto.getAmount());
        } catch (IllegalArgumentException exception) {
            throw new InvalidArgumentException(
                    messages.get("system.withdrawal.amount.invalid"), exception);
        }
        WithdrawalSettings configuration = settings.getWithdrawalSettings();
        Preconditions.checkArgument(amount.compareTo(configuration.minAmount()) >= 0
                        && amount.compareTo(configuration.maxAmount()) <= 0,
                messages.get("system.withdrawal.amount.range.invalid"));
        WithdrawalAmountOptionBo option = new WithdrawalAmountOptionBo();
        option.setAmount(amount);
        return option;
    }

    private void ensureUnique(BigDecimal amount, Long excludedId) {
        long count = count(Wrappers.<WithdrawalAmountOptionBo>lambdaQuery()
                .eq(WithdrawalAmountOptionBo::getAmount, amount)
                .ne(excludedId != null, WithdrawalAmountOptionBo::getId, excludedId));
        Preconditions.checkCondition(count == 0,
                messages.get("system.withdrawal.amountOption.exists"));
    }

    private void validateId(Long optionId) {
        Preconditions.checkArgument(optionId != null && optionId > 0,
                messages.get("system.withdrawal.amountOption.selection.required"));
    }

    private WithdrawalAmountOptionVo toVo(WithdrawalAmountOptionBo option) {
        WithdrawalAmountOptionVo result = new WithdrawalAmountOptionVo();
        result.setId(option.getId());
        result.setCreateTime(option.getCreateTime());
        result.setUpdateTime(option.getUpdateTime());
        result.setAmount(option.getAmount().setScale(2).toPlainString());
        return result;
    }
}
