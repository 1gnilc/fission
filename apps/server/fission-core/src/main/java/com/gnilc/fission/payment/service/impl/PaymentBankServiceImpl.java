package com.gnilc.fission.payment.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.exception.UnknownErrorException;
import com.gnilc.fission.payment.PaymentErrorSanitizer;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.payment.dao.PaymentBankDao;
import com.gnilc.fission.payment.entity.bo.PaymentBankBo;
import com.gnilc.fission.payment.entity.bo.PaymentChannelBo;
import com.gnilc.fission.payment.entity.bo.PaymentProviderBankCodeBo;
import com.gnilc.fission.payment.entity.dto.PaymentBankDto;
import com.gnilc.fission.payment.entity.dto.PaymentBankImportDto;
import com.gnilc.fission.payment.entity.dto.PaymentBankImportRowDto;
import com.gnilc.fission.payment.entity.dto.PaymentBankPageDto;
import com.gnilc.fission.payment.entity.dto.PaymentProviderBankCodeDto;
import com.gnilc.fission.payment.entity.enums.PaymentBankImportMode;
import com.gnilc.fission.payment.entity.enums.PaymentProvider;
import com.gnilc.fission.payment.entity.vo.PaymentBankImportVo;
import com.gnilc.fission.payment.entity.vo.PaymentBankSynchronizationVo;
import com.gnilc.fission.payment.entity.vo.PaymentBankOptionVo;
import com.gnilc.fission.payment.entity.vo.PaymentBankVo;
import com.gnilc.fission.payment.entity.vo.PaymentProviderBankCodeVo;
import com.gnilc.fission.payment.service.PaymentBankRouting;
import com.gnilc.fission.payment.service.PaymentBankService;
import com.gnilc.fission.payment.service.PaymentChannelService;
import com.gnilc.fission.payment.service.PaymentProviderBankCodeService;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategyRegistry;
import com.gnilc.fission.payment.strategy.PaymentProviderEndpoints;
import com.gnilc.fission.payment.strategy.exception.PaymentQueryException;
import com.gnilc.fission.payment.strategy.query.PaymentQueryConfig;
import com.gnilc.fission.payment.strategy.query.ProviderBank;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.net.URI;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

@Slf4j
@Service
public class PaymentBankServiceImpl
        extends ServiceImpl<PaymentBankDao, PaymentBankBo>
        implements PaymentBankService {
    private static final int MAX_IMPORT_ROWS = 1000;
    private static final String ENABLED_TRANSFER_CHANNEL_QUERY = """
            SELECT 1
              FROM nv_payment_provider_bank_code code
              JOIN nv_payment_channel channel ON channel.provider = code.provider
             WHERE code.payment_bank_id = nv_payment_bank.id
               AND channel.enabled = 1
               AND channel.del = 0
            """;

    private final PaymentProviderBankCodeService providerBankCodeService;
    private final I18nMessageService i18nMessageService;

    private final TransactionTemplate transactionTemplate;
    private final RedissonClient redissonClient;
    private final PaymentChannelService channels;
    private final PaymentChannelStrategyRegistry strategies;

    public PaymentBankServiceImpl(
            PaymentProviderBankCodeService providerBankCodeService,
            I18nMessageService i18nMessageService,
            TransactionTemplate transactionTemplate,
            RedissonClient redissonClient,
            PaymentChannelService channels,
            PaymentChannelStrategyRegistry strategies) {
        this.providerBankCodeService = providerBankCodeService;
        this.i18nMessageService = i18nMessageService;
        this.transactionTemplate = transactionTemplate;
        this.redissonClient = redissonClient;
        this.channels = channels;
        this.strategies = strategies;
    }

    @Override
    public Long create(PaymentBankDto dto) {
        return write(() -> createBank(dto));
    }

    private Long createBank(PaymentBankDto dto) {
        PaymentBankBo bank = validateBank(dto);
        Map<PaymentProvider, String> providerBankCodes =
                validateProviderBankCodes(
                        dto.getProviderBankCodes());
        ensureUniqueSymbol(bank.getSymbol(), null);
        ensureProviderBankCodesAvailable(providerBankCodes, null);
        Preconditions.checkError(save(bank),
                i18nMessageService.get("system.payment.bank.save.failed"));
        saveProviderBankCodes(bank.getId(), providerBankCodes);
        return bank.getId();
    }

    @Override
    public void update(Long id, PaymentBankDto dto) {
        write(() -> {
            updateBank(id, dto);
            return null;
        });
    }

    private void updateBank(Long id, PaymentBankDto dto) {
        PaymentBankBo current = requireForUpdate(id);
        PaymentBankBo candidate = validateBank(dto);
        Map<PaymentProvider, String> providerBankCodes =
                validateProviderBankCodes(
                        dto.getProviderBankCodes());
        ensureUniqueSymbol(candidate.getSymbol(), current.getId());
        ensureProviderBankCodesAvailable(providerBankCodes, current.getId());

        current.setName(candidate.getName());
        current.setSymbol(candidate.getSymbol());
        current.setEnabled(candidate.getEnabled());
        Preconditions.checkError(updateById(current),
                i18nMessageService.get("system.payment.bank.save.failed"));
        providerBankCodeService.remove(
                Wrappers.<PaymentProviderBankCodeBo>lambdaQuery()
                        .eq(PaymentProviderBankCodeBo::getPaymentBankId,
                                current.getId()));
        saveProviderBankCodes(current.getId(), providerBankCodes);
    }

    @Override
    public PaymentBankImportVo importBanks(PaymentBankImportDto dto) {
        return write(() -> importBatch(dto));
    }

    private PaymentBankImportVo importBatch(PaymentBankImportDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get(
                        "system.payment.bank.import.required"));
        Preconditions.checkArgument(dto.getProvider() != null,
                i18nMessageService.get("system.payment.bank.import.provider.required"));
        Preconditions.checkArgument(dto.getMode() != null,
                i18nMessageService.get("system.payment.bank.import.mode.required"));
        List<PaymentBankImportRowDto> rows = dto.getBanks();
        validateImportSize(rows);
        Map<String, ProviderBank> uniqueRows = new LinkedHashMap<>();
        validateImportRows(rows).forEach((symbol, row) ->
                uniqueRows.put(symbol, new ProviderBank(row.getBankCode(), row.getName())));
        return applyImport(dto.getProvider(), dto.getMode(), uniqueRows);
    }

    private PaymentBankImportVo applyImport(PaymentProvider provider, PaymentBankImportMode mode,
            Map<String, ProviderBank> uniqueRows) {
        if (mode == PaymentBankImportMode.OVERWRITE) {
            providerBankCodeService.remove(Wrappers.<PaymentProviderBankCodeBo>lambdaQuery()
                    .eq(PaymentProviderBankCodeBo::getProvider, provider));
        }
        int createdCount = 0;
        int mergedCount = 0;
        int unchangedCount = 0;
        for (Map.Entry<String, ProviderBank> entry
                : uniqueRows.entrySet()) {
            String symbol = entry.getKey();
            ProviderBank row = entry.getValue();
            PaymentBankBo current = getBySymbol(symbol, true);
            if (current == null) {
                ensureProviderBankCodeAvailable(
                        provider, row.getBankCode(), null);
                PaymentBankBo bank = new PaymentBankBo();
                bank.setName(row.getName());
                bank.setSymbol(symbol);
                bank.setEnabled(Boolean.TRUE);
                Preconditions.checkError(save(bank),
                        i18nMessageService.get(
                                "system.payment.bank.save.failed"));
                saveProviderBankCode(
                        bank.getId(), provider, row.getBankCode());
                createdCount++;
                continue;
            }

            PaymentProviderBankCodeBo existing = findProviderBankCode(
                    current.getId(), provider);
            if (existing != null) {
                Preconditions.checkArgument(
                        existing.getBankCode().equals(row.getBankCode()),
                        i18nMessageService.get(
                                "system.payment.bank.import.existingMapping.conflict"));
                unchangedCount++;
                continue;
            }
            ensureProviderBankCodeAvailable(
                    provider, row.getBankCode(), current.getId());
            saveProviderBankCode(
                    current.getId(), provider, row.getBankCode());
            mergedCount++;
        }
        return new PaymentBankImportVo(
                createdCount, mergedCount, unchangedCount);
    }

    @Override
    public PageResult<PaymentBankVo> getPage(PaymentBankPageDto dto) {
        PaymentBankPageDto query = dto == null
                ? new PaymentBankPageDto() : dto;
        IPage<PaymentBankBo> page = baseMapper.selectAdminPage(
                query.getPage(), query);
        return PageResult.of(page, toPaymentBankVos(page.getRecords()));
    }

    @Override
    public List<PaymentBankVo> getList() {
        List<PaymentBankBo> banks = lambdaQuery()
                .orderByAsc(PaymentBankBo::getName)
                .orderByAsc(PaymentBankBo::getId)
                .list();
        return toPaymentBankVos(banks);
    }

    @Override
    public PageResult<PaymentBankOptionVo> getEnabledOptionsPage(
            PaymentBankPageDto dto) {
        PaymentBankPageDto query = dto == null
                ? new PaymentBankPageDto() : dto;
        IPage<PaymentBankBo> page = lambdaQuery()
                .eq(PaymentBankBo::getEnabled, true)
                .exists(ENABLED_TRANSFER_CHANNEL_QUERY)
                .like(StringUtils.isNotBlank(query.getName()),
                        PaymentBankBo::getName, query.getName())
                .orderByAsc(PaymentBankBo::getName)
                .orderByAsc(PaymentBankBo::getId)
                .page(query.getPage());
        List<PaymentBankOptionVo> items = page.getRecords().stream()
                .map(this::toOptionVo)
                .toList();
        return PageResult.of(page, items);
    }

    @Override
    public boolean hasProviderBankCodes(Long paymentBankId) {
        return providerBankCodeService.count(Wrappers.<PaymentProviderBankCodeBo>lambdaQuery()
                .eq(PaymentProviderBankCodeBo::getPaymentBankId, paymentBankId)) > 0;
    }

    @Override
    public boolean hasEnabledTransferChannel(Long paymentBankId) {
        return count(Wrappers.<PaymentBankBo>lambdaQuery()
                .eq(PaymentBankBo::getId, paymentBankId)
                .exists(ENABLED_TRANSFER_CHANNEL_QUERY)) > 0;
    }

    @Override
    public Set<Long> findBankIdsWithEnabledTransferChannels(Set<Long> paymentBankIds) {
        if (paymentBankIds.isEmpty()) {
            return Set.of();
        }
        return Set.copyOf(lambdaQuery()
                .select(PaymentBankBo::getId)
                .in(PaymentBankBo::getId, paymentBankIds)
                .exists(ENABLED_TRANSFER_CHANNEL_QUERY)
                .list().stream().map(PaymentBankBo::getId).toList());
    }

    @Override
    public PaymentBankSynchronizationVo synchronizeBanks() {
        // Hold the catalog lock through fetching so an older response cannot overwrite a later edit.
        return locked(() -> {
            PaymentBankSynchronizationVo result = new PaymentBankSynchronizationVo();
            EnumSet<PaymentProvider> queriedProviders = EnumSet.noneOf(PaymentProvider.class);
            for (PaymentChannelBo channel : channels.listEnabled()) {
                URI endpoint = PaymentProviderEndpoints.forProvider(channel.getProvider()).getBankListQuery();
                boolean unsupported = endpoint == null;
                boolean secretEmpty = StringUtils.isBlank(channel.getBankListQuerySecret());
                if (unsupported || secretEmpty) {
                    log.info("Skipping bank list synchronization because the Provider is unsupported or the query secret is empty: "
                                    + "provider={}, channelId={}, unsupported={}, secretEmpty={}",
                            channel.getProvider(), channel.getId(), unsupported, secretEmpty);
                    continue;
                }
                if (!queriedProviders.add(channel.getProvider())) {
                    continue;
                }
                String stage = "QUERY";
                try {
                    List<ProviderBank> banks = strategies.require(channel.getProvider()).queryBanks(
                            new PaymentQueryConfig(channel.getMchId(), channel.getAppId(),
                                    null, endpoint, channel.getBankListQuerySecret()));
                    stage = "IMPORT";
                    transactionTemplate.execute(status -> applyImport(channel.getProvider(), PaymentBankImportMode.OVERWRITE,
                            validateSynchronizedRows(channel.getProvider(), banks)));
                    result.setSucceededCount(result.getSucceededCount() + 1);
                } catch (PaymentQueryException | RuntimeException failure) {
                    result.setFailedCount(result.getFailedCount() + 1);
                    String diagnostic = failure instanceof PaymentQueryException
                            || ("IMPORT".equals(stage) && (failure instanceof InvalidArgumentException
                            || failure instanceof IllegalConditionException || failure instanceof UnknownErrorException))
                            ? failure.getMessage() : "BANK_SYNCHRONIZATION_FAILED";
                    log.error("Bank list synchronization failed: provider={}, channelId={}, stage={}, errorType={}, reason={}",
                            channel.getProvider(), channel.getId(), stage, failure.getClass().getSimpleName(),
                            PaymentErrorSanitizer.sanitize(diagnostic, "BANK_SYNCHRONIZATION_FAILED"),
                            PaymentErrorSanitizer.forLogging(failure));
                }
            }
            return result;
        });
    }

    private void validateImportSize(List<?> rows) {
        Preconditions.checkArgument(CollectionUtils.isNotEmpty(rows) && rows.size() <= MAX_IMPORT_ROWS,
                i18nMessageService.get("system.payment.bank.import.rows.invalid"));
    }

    private Map<String, ProviderBank> validateSynchronizedRows(PaymentProvider provider, List<ProviderBank> rows) {
        validateImportSize(rows);
        Map<String, ProviderBank> selected = new LinkedHashMap<>();
        Map<String, String> symbolsByCode = new HashMap<>();
        for (int index = 0; index < rows.size(); index++) {
            ProviderBank row = rows.get(index);
            int position = index + 1;
            Preconditions.checkArgument(row != null,
                    i18nMessageService.get("system.payment.bank.import.row.required", position));
            String name = StringUtils.normalizeSpace(row.getName());
            Preconditions.checkArgument(isValidBankName(name),
                    i18nMessageService.get("system.payment.bank.import.row.name.invalid", position));
            String code = row.getBankCode();
            Preconditions.checkArgument(isValidProviderBankCode(code),
                    i18nMessageService.get("system.payment.bank.import.row.bankCode.invalid", position));
            String symbol = toSymbol(name);
            String existingSymbol = symbolsByCode.putIfAbsent(code, symbol);
            Preconditions.checkArgument(existingSymbol == null || existingSymbol.equals(symbol),
                    i18nMessageService.get("system.payment.bank.import.code.conflict", position));
            ProviderBank candidate = new ProviderBank(code, name);
            ProviderBank previous = selected.putIfAbsent(symbol, candidate);
            if (previous != null && !previous.getBankCode().equals(code)) {
                PaymentBankBo bank = getBySymbol(symbol, true);
                PaymentProviderBankCodeBo existing = bank == null ? null : findProviderBankCode(bank.getId(), provider);
                if (existing != null && existing.getBankCode().equals(code)) {
                    selected.put(symbol, candidate);
                }
            }
        }
        return selected;
    }

    private <T> T write(Supplier<T> work) {
        return locked(() -> transactionTemplate.execute(status -> work.get()));
    }

    private <T> T locked(Supplier<T> work) {
        RLock lock = redissonClient.getLock("fission:payment:bank:catalog");
        lock.lock();
        try {
            return work.get();
        } finally {
            lock.unlock();
        }
    }

    @Override
    public PaymentBankRouting requireRouting(Long paymentBankId) {
        Preconditions.checkArgument(
                paymentBankId != null && paymentBankId > 0,
                i18nMessageService.get("system.payment.bank.notFound"));
        PaymentBankBo bank = getById(paymentBankId);
        Preconditions.checkCondition(bank != null,
                i18nMessageService.get("system.payment.bank.notFound"));
        Map<PaymentProvider, String> providerBankCodes = new LinkedHashMap<>();
        for (PaymentProviderBankCodeBo providerBankCode
                : listProviderBankCodes(paymentBankId)) {
            providerBankCodes.put(
                    providerBankCode.getProvider(),
                    providerBankCode.getBankCode());
        }
        return new PaymentBankRouting(
                bank.getId(), bank.getName(), providerBankCodes);
    }

    private PaymentBankBo validateBank(PaymentBankDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.payment.bank.required"));
        Preconditions.checkArgument(isValidBankName(dto.getName()),
                i18nMessageService.get("system.payment.bank.name.invalid"));
        Preconditions.checkArgument(dto.getEnabled() != null,
                i18nMessageService.get("system.payment.bank.enabled.required"));

        PaymentBankBo bank = new PaymentBankBo();
        bank.setName(dto.getName());
        String symbol = toSymbol(dto.getName());
        Preconditions.checkArgument(
                symbol.codePointCount(0, symbol.length()) <= 400,
                i18nMessageService.get("system.payment.bank.symbol.invalid"));
        bank.setSymbol(symbol);
        bank.setEnabled(dto.getEnabled());
        return bank;
    }

    private Map<PaymentProvider, String> validateProviderBankCodes(
            List<PaymentProviderBankCodeDto> values) {
        Map<PaymentProvider, String> result = new LinkedHashMap<>();
        if (values != null) {
            for (int index = 0; index < values.size(); index++) {
                int position = index + 1;
                PaymentProviderBankCodeDto value = values.get(index);
                Preconditions.checkArgument(value != null,
                        i18nMessageService.get(
                                "system.payment.bank.providerCode.mapping.required",
                                position));
                Preconditions.checkArgument(value.getProvider() != null,
                        i18nMessageService.get(
                                "system.payment.bank.providerCode.provider.required",
                                position));
                Preconditions.checkArgument(
                        isValidBankCode(value.getBankCode()),
                        i18nMessageService.get(
                                "system.payment.bank.providerCode.bankCode.invalid",
                                position));
                Preconditions.checkArgument(
                        !result.containsKey(value.getProvider()),
                        i18nMessageService.get(
                                "system.payment.bank.providerCode.provider.duplicate",
                                position));
                result.put(value.getProvider(), value.getBankCode());
            }
        }
        return result;
    }

    private Map<String, PaymentBankImportRowDto> validateImportRows(
            List<PaymentBankImportRowDto> rows) {
        Map<String, PaymentBankImportRowDto> uniqueRows = new LinkedHashMap<>();
        Map<String, String> symbolsByBankCode = new HashMap<>();
        for (int index = 0; index < rows.size(); index++) {
            PaymentBankImportRowDto row = rows.get(index);
            validateImportRow(row, index + 1);
            String symbol = toSymbol(row.getName());
            PaymentBankImportRowDto existing = uniqueRows.putIfAbsent(
                    symbol, row);
            Preconditions.checkArgument(existing == null
                            || existing.getBankCode().equals(row.getBankCode()),
                    i18nMessageService.get(
                            "system.payment.bank.import.symbol.conflict",
                            index + 1));
            String existingSymbol = symbolsByBankCode.putIfAbsent(
                    row.getBankCode(), symbol);
            Preconditions.checkArgument(existingSymbol == null
                            || existingSymbol.equals(symbol),
                    i18nMessageService.get(
                            "system.payment.bank.import.code.conflict",
                            index + 1));
        }
        return uniqueRows;
    }

    private void validateImportRow(PaymentBankImportRowDto row, int rowNumber) {
        Preconditions.checkArgument(row != null,
                i18nMessageService.get(
                        "system.payment.bank.import.row.required",
                        rowNumber));
        Preconditions.checkArgument(isValidBankName(row.getName()),
                i18nMessageService.get(
                        "system.payment.bank.import.row.name.invalid",
                        rowNumber));
        Preconditions.checkArgument(isValidBankCode(row.getBankCode()),
                i18nMessageService.get(
                        "system.payment.bank.import.row.bankCode.invalid",
                        rowNumber));
    }

    private boolean isValidBankName(String value) {
        if (value == null || value.isEmpty()) {
            return false;
        }
        int[] codePoints = value.codePoints().toArray();
        if (codePoints.length > 100) {
            return false;
        }
        for (int index = 0; index < codePoints.length; index++) {
            int codePoint = codePoints[index];
            int type = Character.getType(codePoint);
            if (type == Character.CONTROL || type == Character.FORMAT) {
                return false;
            }
            if ((Character.isWhitespace(codePoint)
                    || Character.isSpaceChar(codePoint))
                    && (codePoint != ' '
                    || index == 0
                    || index == codePoints.length - 1)) {
                return false;
            }
        }
        return true;
    }

    private boolean isValidBankCode(String value) {
        return isValidProviderBankCode(value) && !hasBoundaryWhitespace(value);
    }

    private boolean isValidProviderBankCode(String value) {
        return StringUtils.isNotBlank(value) && value.codePointCount(0, value.length()) <= 191;
    }

    private boolean hasBoundaryWhitespace(String value) {
        int first = value.codePointAt(0);
        int last = value.codePointBefore(value.length());
        return Character.isWhitespace(first)
                || Character.isSpaceChar(first)
                || Character.isWhitespace(last)
                || Character.isSpaceChar(last);
    }

    private String toSymbol(String name) {
        return name.replace(" ", "").toUpperCase(Locale.ROOT);
    }

    private void ensureUniqueSymbol(String symbol, Long excludedId) {
        long count = count(Wrappers.<PaymentBankBo>lambdaQuery()
                .eq(PaymentBankBo::getSymbol, symbol)
                .ne(excludedId != null, PaymentBankBo::getId, excludedId));
        Preconditions.checkCondition(count == 0,
                i18nMessageService.get(
                        "system.payment.bank.symbol.exists"));
    }

    private void ensureProviderBankCodesAvailable(
            Map<PaymentProvider, String> providerBankCodes,
            Long excludedPaymentBankId) {
        for (Map.Entry<PaymentProvider, String> entry
                : providerBankCodes.entrySet()) {
            ensureProviderBankCodeAvailable(
                    entry.getKey(), entry.getValue(), excludedPaymentBankId);
        }
    }

    private void ensureProviderBankCodeAvailable(
            PaymentProvider provider,
            String bankCode,
            Long excludedPaymentBankId) {
        long count = providerBankCodeService.count(
                Wrappers.<PaymentProviderBankCodeBo>lambdaQuery()
                        .eq(PaymentProviderBankCodeBo::getProvider, provider)
                        .eq(PaymentProviderBankCodeBo::getBankCode, bankCode)
                        .ne(excludedPaymentBankId != null,
                                PaymentProviderBankCodeBo::getPaymentBankId,
                                excludedPaymentBankId));
        Preconditions.checkCondition(count == 0,
                i18nMessageService.get(
                        "system.payment.bank.providerCode.exists",
                        provider.getValue()));
    }

    private void saveProviderBankCodes(
            Long paymentBankId,
            Map<PaymentProvider, String> providerBankCodes) {
        for (Map.Entry<PaymentProvider, String> entry
                : providerBankCodes.entrySet()) {
            saveProviderBankCode(
                    paymentBankId, entry.getKey(), entry.getValue());
        }
    }

    private void saveProviderBankCode(
            Long paymentBankId,
            PaymentProvider provider,
            String bankCode) {
        PaymentProviderBankCodeBo result = new PaymentProviderBankCodeBo();
        result.setPaymentBankId(paymentBankId);
        result.setProvider(provider);
        result.setBankCode(bankCode);
        Preconditions.checkError(providerBankCodeService.save(result),
                i18nMessageService.get("system.payment.bank.save.failed"));
    }

    private PaymentProviderBankCodeBo findProviderBankCode(
            Long paymentBankId, PaymentProvider provider) {
        return providerBankCodeService.getOne(
                Wrappers.<PaymentProviderBankCodeBo>lambdaQuery()
                        .eq(PaymentProviderBankCodeBo::getPaymentBankId,
                                paymentBankId)
                        .eq(PaymentProviderBankCodeBo::getProvider, provider));
    }

    private List<PaymentProviderBankCodeBo> listProviderBankCodes(
            Long paymentBankId) {
        return providerBankCodeService.list(
                Wrappers.<PaymentProviderBankCodeBo>lambdaQuery()
                        .eq(PaymentProviderBankCodeBo::getPaymentBankId,
                                paymentBankId)
                        .orderByAsc(
                                PaymentProviderBankCodeBo::getProvider));
    }

    private PaymentBankBo requireForUpdate(Long id) {
        Preconditions.checkArgument(id != null && id > 0,
                i18nMessageService.get("system.payment.bank.notFound"));
        PaymentBankBo bank = lambdaQuery()
                .eq(PaymentBankBo::getId, id)
                .last("FOR UPDATE")
                .one();
        Preconditions.checkCondition(bank != null,
                i18nMessageService.get("system.payment.bank.notFound"));
        return bank;
    }

    private PaymentBankBo getBySymbol(String symbol, boolean lock) {
        return lambdaQuery()
                .eq(PaymentBankBo::getSymbol, symbol)
                .last(lock, "FOR UPDATE")
                .one();
    }

    private Map<Long, List<PaymentProviderBankCodeVo>> groupProviderBankCodes(
            List<PaymentProviderBankCodeBo> providerBankCodes) {
        Map<Long, List<PaymentProviderBankCodeVo>> result = new HashMap<>();
        for (PaymentProviderBankCodeBo providerBankCode : providerBankCodes) {
            result.computeIfAbsent(
                            providerBankCode.getPaymentBankId(),
                            ignored -> new ArrayList<>())
                    .add(toVo(providerBankCode));
        }
        return result;
    }

    private List<PaymentBankVo> toPaymentBankVos(List<PaymentBankBo> banks) {
        if (banks.isEmpty()) {
            return List.of();
        }
        List<Long> bankIds = banks.stream().map(PaymentBankBo::getId).toList();
        Map<Long, List<PaymentProviderBankCodeVo>> providerBankCodes =
                groupProviderBankCodes(providerBankCodeService.list(
                        Wrappers.<PaymentProviderBankCodeBo>lambdaQuery()
                                .in(PaymentProviderBankCodeBo::getPaymentBankId,
                                        bankIds)
                                .orderByAsc(
                                        PaymentProviderBankCodeBo::getProvider)));
        return banks.stream()
                .map(bank -> toVo(bank, providerBankCodes.getOrDefault(
                        bank.getId(), List.of())))
                .toList();
    }

    private PaymentBankVo toVo(
            PaymentBankBo bank,
            List<PaymentProviderBankCodeVo> providerBankCodes) {
        PaymentBankVo result = new PaymentBankVo();
        result.setId(bank.getId());
        result.setName(bank.getName());
        result.setSymbol(bank.getSymbol());
        result.setProviderBankCodes(providerBankCodes);
        result.setEnabled(bank.getEnabled());
        return result;
    }

    private PaymentBankOptionVo toOptionVo(PaymentBankBo bank) {
        PaymentBankOptionVo result = new PaymentBankOptionVo();
        result.setId(bank.getId());
        result.setName(bank.getName());
        return result;
    }

    private PaymentProviderBankCodeVo toVo(
            PaymentProviderBankCodeBo providerBankCode) {
        PaymentProviderBankCodeVo result = new PaymentProviderBankCodeVo();
        result.setProvider(providerBankCode.getProvider());
        result.setBankCode(providerBankCode.getBankCode());
        return result;
    }

}
