package com.gnilc.fission.deposit.service.impl;

import com.gnilc.common.utils.DecimalUtils;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.deposit.dao.DepositAmountOptionDao;
import com.gnilc.fission.deposit.entity.bo.DepositAmountOptionBo;
import com.gnilc.fission.deposit.entity.dto.DepositAmountOptionDto;
import com.gnilc.fission.deposit.entity.vo.DepositAmountOptionVo;
import com.gnilc.fission.deposit.service.DepositAmountOptionService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/** Deposit Amount Option 管理服务实现。 */
@Service
public class DepositAmountOptionServiceImpl
        extends ServiceImpl<DepositAmountOptionDao, DepositAmountOptionBo>
        implements DepositAmountOptionService {
    private final I18nMessageService i18nMessageService;

    public DepositAmountOptionServiceImpl(I18nMessageService i18nMessageService) {
        this.i18nMessageService = i18nMessageService;
    }

    @Transactional
    @Override
    public Long create(DepositAmountOptionDto dto) {
        DepositAmountOptionBo option = validate(dto);
        ensureUnique(option.getAmount(), null);
        Preconditions.checkError(save(option),
                i18nMessageService.get("system.deposit.amountOption.save.failed"));
        return option.getId();
    }

    /** 只更新可选充值金额及赠金配置；已创建充值保存自己的快照，不随此配置更新重新计算。 */
    @Transactional
    @Override
    public void update(Long optionId, DepositAmountOptionDto dto) {
        validateId(optionId);
        DepositAmountOptionBo current = getById(optionId);
        Preconditions.checkCondition(current != null,
                i18nMessageService.get("system.deposit.amountOption.notFound"));
        DepositAmountOptionBo candidate = validate(dto);
        ensureUnique(candidate.getAmount(), optionId);
        current.setAmount(candidate.getAmount());
        current.setGift(candidate.getGift());
        Preconditions.checkError(updateById(current),
                i18nMessageService.get("system.deposit.amountOption.save.failed"));
    }

    @Transactional
    @Override
    public void remove(Long optionId) {
        validateId(optionId);
        Preconditions.checkCondition(getById(optionId) != null,
                i18nMessageService.get("system.deposit.amountOption.notFound"));
        Preconditions.checkError(removeById(optionId),
                i18nMessageService.get("system.deposit.amountOption.remove.failed"));
    }

    @Override
    public List<DepositAmountOptionBo> listAscending() {
        return list(Wrappers.<DepositAmountOptionBo>lambdaQuery()
                .orderByAsc(DepositAmountOptionBo::getAmount)
                .orderByAsc(DepositAmountOptionBo::getId));
    }

    @Override
    public List<DepositAmountOptionVo> getList() {
        return listAscending().stream().map(this::toVo).toList();
    }

    @Override
    public DepositAmountOptionBo getByAmount(BigDecimal amount) {
        if (amount == null) {
            return null;
        }
        return getOne(Wrappers.<DepositAmountOptionBo>lambdaQuery()
                .eq(DepositAmountOptionBo::getAmount, amount));
    }

    private DepositAmountOptionBo validate(DepositAmountOptionDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.deposit.amountOption.required"));
        DepositAmountOptionBo option = new DepositAmountOptionBo();
        option.setAmount(parse(dto.getAmount()));
        Preconditions.checkArgument(option.getAmount().signum() > 0,
                i18nMessageService.get("system.deposit.amount.invalid"));
        option.setGift(parse(dto.getGift()));
        return option;
    }

    private BigDecimal parse(String value) {
        try {
            if (value == null || !value.matches("(?:0|[1-9][0-9]{0,16})(?:\\.[0-9]+)?")) {
                throw new IllegalArgumentException("Invalid Deposit amount");
            }
            BigDecimal amount = new BigDecimal(value);
            if (amount.signum() < 0 || !DecimalUtils.hasAtMostDecimalPlaces(amount)) {
                throw new IllegalArgumentException("Invalid Deposit amount");
            }
            return amount;
        } catch (IllegalArgumentException exception) {
            throw new InvalidArgumentException(
                    i18nMessageService.get("system.deposit.amount.invalid"), exception);
        }
    }

    private void ensureUnique(BigDecimal amount, Long excludedId) {
        long count = count(Wrappers.<DepositAmountOptionBo>lambdaQuery()
                .eq(DepositAmountOptionBo::getAmount, amount)
                .ne(excludedId != null, DepositAmountOptionBo::getId, excludedId));
        Preconditions.checkCondition(count == 0,
                i18nMessageService.get("system.deposit.amountOption.exists"));
    }

    private void validateId(Long optionId) {
        Preconditions.checkArgument(optionId != null && optionId > 0,
                i18nMessageService.get("system.deposit.amountOption.selection.required"));
    }

    private DepositAmountOptionVo toVo(DepositAmountOptionBo option) {
        DepositAmountOptionVo result = new DepositAmountOptionVo();
        result.setId(option.getId());
        result.setCreateTime(option.getCreateTime());
        result.setUpdateTime(option.getUpdateTime());
        result.setAmount(option.getAmount());
        result.setGift(option.getGift());
        return result;
    }
}
