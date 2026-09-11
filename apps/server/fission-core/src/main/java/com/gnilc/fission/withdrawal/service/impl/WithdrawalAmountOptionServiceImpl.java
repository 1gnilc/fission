package com.gnilc.fission.withdrawal.service.impl;

import com.gnilc.common.utils.DecimalUtils;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.setting.service.SettingService;
import com.gnilc.fission.setting.service.WithdrawalSettings;
import com.gnilc.fission.withdrawal.dao.WithdrawalAmountOptionDao;
import com.gnilc.fission.withdrawal.entity.bo.WithdrawalAmountOptionBo;
import com.gnilc.fission.withdrawal.entity.dto.WithdrawalAmountOptionDto;
import com.gnilc.fission.withdrawal.entity.vo.WithdrawalAmountOptionVo;
import com.gnilc.fission.withdrawal.service.WithdrawalAmountOptionService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/** Withdrawal Amount Option 管理服务实现。 */
@Service
public class WithdrawalAmountOptionServiceImpl
        extends ServiceImpl<WithdrawalAmountOptionDao, WithdrawalAmountOptionBo>
        implements WithdrawalAmountOptionService {
    private final SettingService settingService;
    private final I18nMessageService i18nMessageService;

    public WithdrawalAmountOptionServiceImpl(
            SettingService settingService,
            I18nMessageService i18nMessageService) {
        this.settingService = settingService;
        this.i18nMessageService = i18nMessageService;
    }

    @Transactional
    @Override
    public Long create(WithdrawalAmountOptionDto dto) {
        WithdrawalAmountOptionBo option = validate(dto);
        ensureUnique(option.getAmount(), null);
        Preconditions.checkError(save(option),
                i18nMessageService.get("system.withdrawal.amountOption.save.failed"));
        return option.getId();
    }

    @Transactional
    @Override
    public void update(Long optionId, WithdrawalAmountOptionDto dto) {
        validateId(optionId);
        WithdrawalAmountOptionBo current = getById(optionId);
        Preconditions.checkCondition(current != null,
                i18nMessageService.get("system.withdrawal.amountOption.notFound"));
        WithdrawalAmountOptionBo candidate = validate(dto);
        ensureUnique(candidate.getAmount(), optionId);
        current.setAmount(candidate.getAmount());
        Preconditions.checkError(updateById(current),
                i18nMessageService.get("system.withdrawal.amountOption.save.failed"));
    }

    @Transactional
    @Override
    public void remove(Long optionId) {
        validateId(optionId);
        Preconditions.checkCondition(getById(optionId) != null,
                i18nMessageService.get("system.withdrawal.amountOption.notFound"));
        Preconditions.checkError(removeById(optionId),
                i18nMessageService.get("system.withdrawal.amountOption.remove.failed"));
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
                i18nMessageService.get("system.withdrawal.amountOption.required"));
        BigDecimal amount;
        try {
            String value = dto.getAmount();
            if (value == null || !value.matches("(?:0|[1-9][0-9]{0,16})(?:\\.[0-9]+)?")) {
                throw new IllegalArgumentException("Invalid Withdrawal amount");
            }
            amount = new BigDecimal(value);
            if (amount.signum() <= 0 || !DecimalUtils.hasAtMostDecimalPlaces(amount, 0)) {
                throw new IllegalArgumentException("Invalid Withdrawal amount");
            }
        } catch (IllegalArgumentException exception) {
            throw new InvalidArgumentException(
                    i18nMessageService.get("system.withdrawal.amount.invalid"), exception);
        }
        WithdrawalSettings configuration = settingService.getWithdrawalSettings();
        Preconditions.checkArgument(amount.compareTo(configuration.getMinAmount()) >= 0
                        && amount.compareTo(configuration.getMaxAmount()) <= 0,
                i18nMessageService.get("system.withdrawal.amount.range.invalid"));
        WithdrawalAmountOptionBo option = new WithdrawalAmountOptionBo();
        option.setAmount(amount);
        return option;
    }

    private void ensureUnique(BigDecimal amount, Long excludedId) {
        long count = count(Wrappers.<WithdrawalAmountOptionBo>lambdaQuery()
                .eq(WithdrawalAmountOptionBo::getAmount, amount)
                .ne(excludedId != null, WithdrawalAmountOptionBo::getId, excludedId));
        Preconditions.checkCondition(count == 0,
                i18nMessageService.get("system.withdrawal.amountOption.exists"));
    }

    private void validateId(Long optionId) {
        Preconditions.checkArgument(optionId != null && optionId > 0,
                i18nMessageService.get("system.withdrawal.amountOption.selection.required"));
    }

    private WithdrawalAmountOptionVo toVo(WithdrawalAmountOptionBo option) {
        WithdrawalAmountOptionVo result = new WithdrawalAmountOptionVo();
        result.setId(option.getId());
        result.setCreateTime(option.getCreateTime());
        result.setUpdateTime(option.getUpdateTime());
        result.setAmount(option.getAmount());
        return result;
    }
}
