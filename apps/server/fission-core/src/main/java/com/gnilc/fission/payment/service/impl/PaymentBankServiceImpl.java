package com.gnilc.fission.payment.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.payment.PaymentBankChannelTags;
import com.gnilc.fission.payment.dao.PaymentBankDao;
import com.gnilc.fission.payment.entity.bo.PaymentBankBo;
import com.gnilc.fission.payment.entity.dto.PaymentBankDto;
import com.gnilc.fission.payment.entity.dto.PaymentBankImportDto;
import com.gnilc.fission.payment.entity.dto.PaymentBankImportRowDto;
import com.gnilc.fission.payment.entity.vo.PaymentBankImportVo;
import com.gnilc.fission.payment.entity.vo.PaymentBankVo;
import com.gnilc.fission.payment.service.PaymentBankService;
import com.gnilc.fission.utils.ClientBusinessStringRules;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class PaymentBankServiceImpl
        extends ServiceImpl<PaymentBankDao, PaymentBankBo>
        implements PaymentBankService {
    private static final int MAX_IMPORT_ROWS = 1000;

    private final I18nMessageService i18nMessageService;

    public PaymentBankServiceImpl(I18nMessageService i18nMessageService) {
        this.i18nMessageService = i18nMessageService;
    }

    @Override
    @Transactional
    public Long create(PaymentBankDto dto) {
        PaymentBankBo bank = validate(dto);
        ensureUnique(bank.getBankCode(), null);
        Preconditions.checkError(save(bank), message("save.failed"));
        return bank.getId();
    }

    @Override
    @Transactional
    public void update(Long id, PaymentBankDto dto) {
        PaymentBankBo current = requireForUpdate(id);
        PaymentBankBo candidate = validate(dto);
        Preconditions.checkArgument(
                current.getBankCode().equals(candidate.getBankCode()),
                message("identity.immutable"));
        current.setName(candidate.getName());
        current.setChannelTags(candidate.getChannelTags());
        current.setEnabled(candidate.getEnabled());
        Preconditions.checkError(updateById(current), message("save.failed"));
    }

    @Override
    @Transactional
    public PaymentBankImportVo importBanks(PaymentBankImportDto dto) {
        Preconditions.checkArgument(dto != null, message("import.required"));
        String batchTags = canonicalTags(dto.getChannelTags());
        List<PaymentBankImportRowDto> rows = dto.getBanks();
        Preconditions.checkArgument(rows != null
                        && !rows.isEmpty()
                        && rows.size() <= MAX_IMPORT_ROWS,
                message("import.rows.invalid"));

        Map<String, PaymentBankImportRowDto> uniqueRows = new LinkedHashMap<>();
        for (int index = 0; index < rows.size(); index++) {
            PaymentBankImportRowDto row = rows.get(index);
            validateImportRow(row, index + 1);
            uniqueRows.putIfAbsent(row.getBankCode(), row);
        }

        int createdCount = 0;
        int mergedCount = 0;
        int unchangedCount = 0;
        List<Long> batchTagValues = PaymentBankChannelTags.parse(batchTags);
        for (PaymentBankImportRowDto row : uniqueRows.values()) {
            PaymentBankBo current = getByBankCode(row.getBankCode(), true);
            if (current == null) {
                PaymentBankBo bank = new PaymentBankBo();
                bank.setName(row.getName());
                bank.setBankCode(row.getBankCode());
                bank.setChannelTags(batchTags);
                bank.setEnabled(Boolean.TRUE);
                Preconditions.checkError(save(bank), message("save.failed"));
                createdCount++;
                continue;
            }
            String merged = PaymentBankChannelTags.union(
                    current.getChannelTags(), batchTagValues);
            if (merged.equals(current.getChannelTags())) {
                unchangedCount++;
                continue;
            }
            current.setChannelTags(merged);
            Preconditions.checkError(updateById(current), message("save.failed"));
            mergedCount++;
        }
        return new PaymentBankImportVo(
                createdCount, mergedCount, unchangedCount);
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

    @Override
    public PaymentBankBo getByBankCode(String bankCode) {
        return getByBankCode(bankCode, false);
    }

    private PaymentBankBo validate(PaymentBankDto dto) {
        Preconditions.checkArgument(dto != null, message("required"));
        Preconditions.checkArgument(
                ClientBusinessStringRules.isCanonicalDisplayName(dto.getName(), 100),
                message("name.invalid"));
        Preconditions.checkArgument(dto.getEnabled() != null,
                message("enabled.required"));

        PaymentBankBo bank = new PaymentBankBo();
        bank.setName(dto.getName());
        bank.setBankCode(requiredCode(dto.getBankCode()));
        bank.setChannelTags(canonicalTags(dto.getChannelTags()));
        bank.setEnabled(dto.getEnabled());
        return bank;
    }

    private void validateImportRow(PaymentBankImportRowDto row, int rowNumber) {
        String bankCode = row == null || StringUtils.isEmpty(row.getBankCode())
                ? "<missing>" : row.getBankCode();
        Preconditions.checkArgument(row != null
                        && ClientBusinessStringRules.isCanonicalDisplayName(
                        row.getName(), 100)
                        && isValidCode(row.getBankCode()),
                message("import.row.invalid", rowNumber, bankCode));
    }

    private String requiredCode(String value) {
        Preconditions.checkArgument(isValidCode(value),
                message("code.invalid"));
        return value;
    }

    private boolean isValidCode(String value) {
        return StringUtils.isNotEmpty(value)
                && value.codePointCount(0, value.length()) <= 191
                && !ClientBusinessStringRules.hasBoundaryWhitespace(value);
    }

    private String canonicalTags(List<Long> values) {
        try {
            return PaymentBankChannelTags.serialize(values);
        } catch (IllegalArgumentException exception) {
            throw new com.gnilc.common.exception.InvalidArgumentException(
                    message("channelTags.invalid"), exception);
        }
    }

    private void ensureUnique(String bankCode, Long excludedId) {
        long count = count(Wrappers.<PaymentBankBo>lambdaQuery()
                .eq(PaymentBankBo::getBankCode, bankCode)
                .ne(excludedId != null, PaymentBankBo::getId, excludedId));
        Preconditions.checkCondition(count == 0, message("identity.exists"));
    }

    private PaymentBankBo requireForUpdate(Long id) {
        Preconditions.checkArgument(id != null && id > 0, message("notFound"));
        PaymentBankBo bank = lambdaQuery()
                .eq(PaymentBankBo::getId, id)
                .last("FOR UPDATE")
                .one();
        Preconditions.checkCondition(bank != null, message("notFound"));
        return bank;
    }

    private PaymentBankBo getByBankCode(String bankCode, boolean lock) {
        if (bankCode == null) {
            return null;
        }
        return lambdaQuery()
                .eq(PaymentBankBo::getBankCode, bankCode)
                .last(lock, "FOR UPDATE")
                .one();
    }

    private PaymentBankVo toVo(PaymentBankBo bank) {
        PaymentBankVo result = new PaymentBankVo();
        result.setId(bank.getId());
        result.setName(bank.getName());
        result.setBankCode(bank.getBankCode());
        result.setChannelTags(PaymentBankChannelTags.parse(bank.getChannelTags()));
        result.setEnabled(bank.getEnabled());
        return result;
    }

    private String message(String suffix, Object... arguments) {
        return i18nMessageService.get(
                "system.payment.bank." + suffix, arguments);
    }
}
