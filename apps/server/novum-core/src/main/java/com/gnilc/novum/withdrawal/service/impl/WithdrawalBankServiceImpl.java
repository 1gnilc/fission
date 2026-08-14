package com.gnilc.novum.withdrawal.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.novum.utils.ClientBusinessStringRules;
import com.gnilc.novum.withdrawal.dao.WithdrawalAccountDao;
import com.gnilc.novum.withdrawal.dao.WithdrawalBankDao;
import com.gnilc.novum.withdrawal.entity.bo.WithdrawalBankBo;
import com.gnilc.novum.withdrawal.entity.dto.WithdrawalBankDto;
import com.gnilc.novum.withdrawal.entity.vo.WithdrawalBankVo;
import com.gnilc.novum.withdrawal.service.WithdrawalBankService;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Withdrawal Bank 持久化管理实现。 */
@Service
public class WithdrawalBankServiceImpl
        extends ServiceImpl<WithdrawalBankDao, WithdrawalBankBo>
        implements WithdrawalBankService {
    private final WithdrawalAccountDao withdrawalAccountDao;
    private final I18nMessageService messages;

    public WithdrawalBankServiceImpl(
            WithdrawalAccountDao withdrawalAccountDao,
            I18nMessageService messages) {
        this.withdrawalAccountDao = withdrawalAccountDao;
        this.messages = messages;
    }

    @Override
    public WithdrawalBankBo getEnabledByCode(String code) {
        if (code == null) {
            return null;
        }
        return lambdaQuery()
                .eq(WithdrawalBankBo::getCode, code)
                .eq(WithdrawalBankBo::getStatus, true)
                .one();
    }

    @Override
    public List<WithdrawalBankVo> getList(boolean enabledOnly) {
        return lambdaQuery()
                .eq(enabledOnly, WithdrawalBankBo::getStatus, true)
                .orderByAsc(WithdrawalBankBo::getName)
                .orderByAsc(WithdrawalBankBo::getId)
                .list().stream().map(this::toVo).toList();
    }

    @Override
    @Transactional
    public Long create(WithdrawalBankDto dto) {
        validate(dto);
        WithdrawalBankBo bank = new WithdrawalBankBo();
        bank.setName(dto.getName());
        bank.setCode(dto.getCode());
        bank.setStatus(dto.getStatus());
        Preconditions.checkError(save(bank),
                messages.get("system.withdrawal.bank.save.failed"));
        return bank.getId();
    }

    @Override
    @Transactional
    public void update(Long id, WithdrawalBankDto dto) {
        validate(dto);
        WithdrawalBankBo bank = getById(id);
        Preconditions.checkCondition(bank != null,
                messages.get("system.withdrawal.bank.notFound"));
        Preconditions.checkArgument(bank.getCode().equals(dto.getCode()),
                messages.get("system.withdrawal.bank.code.immutable"));
        bank.setName(dto.getName());
        bank.setStatus(dto.getStatus());
        Preconditions.checkError(updateById(bank),
                messages.get("system.withdrawal.bank.save.failed"));
    }

    @Override
    @Transactional
    public void remove(Long id) {
        WithdrawalBankBo bank = getById(id);
        Preconditions.checkCondition(bank != null,
                messages.get("system.withdrawal.bank.notFound"));
        Preconditions.checkCondition(withdrawalAccountDao.countByBankCode(bank.getCode()) == 0,
                messages.get("system.withdrawal.bank.referenced"));
        Preconditions.checkError(removeById(id),
                messages.get("system.withdrawal.bank.remove.failed"));
    }

    private void validate(WithdrawalBankDto dto) {
        Preconditions.checkArgument(dto != null
                        && ClientBusinessStringRules.isCanonicalDisplayName(
                        dto.getName(), 100)
                        && StringUtils.isNotEmpty(dto.getCode())
                        && dto.getCode().codePointCount(0, dto.getCode().length()) <= 191
                        && dto.getStatus() != null,
                messages.get("system.withdrawal.bank.invalid"));
    }

    private WithdrawalBankVo toVo(WithdrawalBankBo bank) {
        WithdrawalBankVo result = new WithdrawalBankVo();
        result.setId(bank.getId());
        result.setName(bank.getName());
        result.setCode(bank.getCode());
        result.setStatus(bank.getStatus());
        return result;
    }
}
