package com.gnilc.novum.payment.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.novum.payment.dao.PaymentBankDao;
import com.gnilc.novum.payment.entity.bo.PaymentBankBo;
import com.gnilc.novum.payment.entity.dto.PaymentBankDto;
import com.gnilc.novum.payment.entity.vo.PaymentBankVo;
import com.gnilc.novum.payment.service.PaymentBankService;
import com.gnilc.novum.utils.ClientBusinessStringRules;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class PaymentBankServiceImpl
        extends ServiceImpl<PaymentBankDao, PaymentBankBo>
        implements PaymentBankService {
    private final I18nMessageService messages;

    public PaymentBankServiceImpl(I18nMessageService messages) {
        this.messages = messages;
    }

    @Override
    @Transactional
    public Long create(PaymentBankDto dto) {
        PaymentBankBo bank = validate(dto);
        ensureUnique(bank, null);
        Preconditions.checkError(save(bank), message("save.failed"));
        return bank.getId();
    }

    @Override
    @Transactional
    public void update(Long id, PaymentBankDto dto) {
        PaymentBankBo current = require(id);
        PaymentBankBo candidate = validate(dto);
        Preconditions.checkArgument(
                current.getProvider() == candidate.getProvider()
                        && current.getProviderChannelCode().equals(
                        candidate.getProviderChannelCode())
                        && current.getBankCode().equals(candidate.getBankCode()),
                message("identity.immutable"));
        current.setName(candidate.getName());
        current.setEnabled(candidate.getEnabled());
        Preconditions.checkError(updateById(current), message("save.failed"));
    }

    @Override
    public List<PaymentBankVo> getList(boolean enabledOnly) {
        return lambdaQuery()
                .eq(enabledOnly, PaymentBankBo::getEnabled, true)
                .orderByAsc(PaymentBankBo::getName)
                .orderByAsc(PaymentBankBo::getId)
                .list().stream().map(this::toVo).toList();
    }

    @Override
    public PaymentBankBo getEnabled(Long id) {
        if (id == null) {
            return null;
        }
        return lambdaQuery()
                .eq(PaymentBankBo::getId, id)
                .eq(PaymentBankBo::getEnabled, true)
                .one();
    }

    private PaymentBankBo validate(PaymentBankDto dto) {
        Preconditions.checkArgument(dto != null, message("required"));
        Preconditions.checkArgument(dto.getProvider() != null,
                message("provider.invalid"));
        Preconditions.checkArgument(
                ClientBusinessStringRules.isCanonicalDisplayName(dto.getName(), 100),
                message("name.invalid"));
        Preconditions.checkArgument(dto.getEnabled() != null,
                message("enabled.required"));

        PaymentBankBo bank = new PaymentBankBo();
        bank.setProvider(dto.getProvider());
        bank.setProviderChannelCode(required(dto.getProviderChannelCode()));
        bank.setName(dto.getName());
        bank.setBankCode(required(dto.getBankCode()));
        bank.setEnabled(dto.getEnabled());
        return bank;
    }

    private String required(String value) {
        Preconditions.checkArgument(StringUtils.isNotEmpty(value)
                        && value.codePointCount(0, value.length()) <= 191
                        && !ClientBusinessStringRules.hasBoundaryWhitespace(value),
                message("code.invalid"));
        return value;
    }

    private void ensureUnique(PaymentBankBo bank, Long excludedId) {
        long count = count(Wrappers.<PaymentBankBo>lambdaQuery()
                .eq(PaymentBankBo::getProvider, bank.getProvider())
                .eq(PaymentBankBo::getProviderChannelCode,
                        bank.getProviderChannelCode())
                .eq(PaymentBankBo::getBankCode, bank.getBankCode())
                .ne(excludedId != null, PaymentBankBo::getId, excludedId));
        Preconditions.checkCondition(count == 0, message("identity.exists"));
    }

    private PaymentBankBo require(Long id) {
        Preconditions.checkArgument(id != null && id > 0, message("notFound"));
        PaymentBankBo bank = getById(id);
        Preconditions.checkCondition(bank != null, message("notFound"));
        return bank;
    }

    private PaymentBankVo toVo(PaymentBankBo bank) {
        PaymentBankVo result = new PaymentBankVo();
        result.setId(bank.getId());
        result.setProvider(bank.getProvider());
        result.setProviderChannelCode(bank.getProviderChannelCode());
        result.setName(bank.getName());
        result.setBankCode(bank.getBankCode());
        result.setEnabled(bank.getEnabled());
        return result;
    }

    private String message(String suffix) {
        return messages.get("system.payment.bank." + suffix);
    }
}
