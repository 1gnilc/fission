package com.gnilc.novum.deposit.service;

import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.exception.UnknownErrorException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.novum.customer.entity.bo.CustomerBo;
import com.gnilc.novum.customer.service.CustomerContextService;
import com.gnilc.novum.deposit.DepositAmountRules;
import com.gnilc.novum.deposit.config.PaymentProperties;
import com.gnilc.novum.deposit.entity.bo.DepositAmountOptionBo;
import com.gnilc.novum.deposit.entity.bo.DepositBo;
import com.gnilc.novum.deposit.entity.bo.DepositChannelBo;
import com.gnilc.novum.deposit.entity.bo.PaymentTransactionBo;
import com.gnilc.novum.deposit.entity.dto.DepositInitiateDto;
import com.gnilc.novum.deposit.entity.dto.DepositPageDto;
import com.gnilc.novum.deposit.entity.enums.DepositStatus;
import com.gnilc.novum.deposit.entity.enums.PaymentTransactionStatus;
import com.gnilc.novum.deposit.entity.vo.DepositInitiateVo;
import com.gnilc.novum.deposit.entity.vo.CustomerDepositVo;
import com.gnilc.novum.deposit.entity.vo.DepositContinueVo;
import com.gnilc.novum.deposit.strategy.DepositChannelStrategy;
import com.gnilc.novum.deposit.strategy.DepositInitiateResult;
import com.gnilc.novum.setting.SettingKeys;
import com.gnilc.novum.setting.service.SettingService;
import com.gnilc.novum.utils.IdUtils;
import com.gnilc.novum.utils.ClientBusinessStringRules;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.gnilc.common.utils.PageResult;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.regex.Pattern;

/** Customer Deposit 应用工作流。 */
@Service
public class DepositService {
    private static final Pattern CONTROL_PATTERN = Pattern.compile("[\\p{Cc}\\p{Cf}]");

    private final CustomerContextService customerContextService;
    private final DepositAmountOptionService depositAmountOptionService;
    private final DepositChannelService depositChannelService;
    private final DepositPersistenceService depositPersistenceService;
    private final DepositRecordService depositRecordService;
    private final PaymentTransactionService paymentTransactionService;
    private final SettingService settingService;
    private final List<DepositChannelStrategy> strategies;
    private final PaymentProperties paymentProperties;
    private final I18nMessageService messages;

    public DepositService(
            CustomerContextService customerContextService,
            DepositAmountOptionService depositAmountOptionService,
            DepositChannelService depositChannelService,
            DepositPersistenceService depositPersistenceService,
            DepositRecordService depositRecordService,
            PaymentTransactionService paymentTransactionService,
            SettingService settingService,
            List<DepositChannelStrategy> strategies,
            PaymentProperties paymentProperties,
            I18nMessageService messages) {
        this.customerContextService = customerContextService;
        this.depositAmountOptionService = depositAmountOptionService;
        this.depositChannelService = depositChannelService;
        this.depositPersistenceService = depositPersistenceService;
        this.depositRecordService = depositRecordService;
        this.paymentTransactionService = paymentTransactionService;
        this.settingService = settingService;
        this.strategies = strategies;
        this.paymentProperties = paymentProperties;
        this.messages = messages;
    }

    public DepositInitiateVo initiate(DepositInitiateDto dto) {
        Preconditions.checkArgument(dto != null,
                messages.get("system.deposit.initiate.required"));
        BigDecimal amount = parseAmount(dto.getAmount());
        DepositAmountOptionBo option = depositAmountOptionService.getByAmount(amount);
        Preconditions.checkArgument(option != null,
                messages.get("system.deposit.amount.unavailable"));
        DepositChannelBo channel = depositChannelService.getAvailable(
                dto.getChannelId(), amount);
        Preconditions.checkArgument(channel != null,
                messages.get("system.deposit.channel.unavailable"));
        String redirectUrl = validateRedirectUrl(dto.getRedirectUrl());
        CustomerBo customer = customerContextService.requireCurrentCustomer();

        DepositBo deposit = buildDeposit(customer, channel, option);
        DepositChannelStrategy strategy = selectStrategy(channel, deposit);
        DepositRecords records = persistNewRecords(deposit, channel, redirectUrl);

        try {
            DepositInitiateResult initiated = strategy.initiate(
                    channel, records.deposit(), records.transaction());
            String payUrl = validatePaymentUrl(initiated == null ? null : initiated.payUrl());
            DepositRecords updated = depositPersistenceService.completeInitiation(records, payUrl);
            if (isPaid(updated)) {
                return result(updated.deposit().getTxnId(), DepositStatus.PAID, null);
            }
            return result(updated.deposit().getTxnId(), DepositStatus.PENDING, payUrl);
        } catch (RuntimeException exception) {
            if (depositPersistenceService.closeInitiation(records)) {
                throw new UnknownErrorException(
                        messages.get("system.deposit.initiate.failed"), exception);
            }
            DepositRecords current = depositPersistenceService.getRecords(
                    records.deposit().getTxnId());
            if (isPaid(current)) {
                return result(current.deposit().getTxnId(), DepositStatus.PAID, null);
            }
            throw new UnknownErrorException(
                    messages.get("system.deposit.state.conflict"), exception);
        }
    }

    public PageResult<CustomerDepositVo> getPage(DepositPageDto dto) {
        Preconditions.checkArgument(dto != null,
                messages.get("system.deposit.query.required"));
        CustomerBo customer = customerContextService.requireCurrentCustomer();
        IPage<?> requested = dto.getPage();
        IPage<DepositBo> page = depositRecordService.getCustomerPage(
                customer.getId(), dto.getStatus(), requested.getCurrent(), requested.getSize());
        List<String> txnIds = page.getRecords().stream()
                .map(DepositBo::getTxnId)
                .toList();
        Map<String, PaymentTransactionBo> transactionByTxnId =
                paymentTransactionService.getByTxnIds(txnIds).stream()
                        .collect(Collectors.toMap(
                                PaymentTransactionBo::getTxnId,
                                Function.identity()));
        List<CustomerDepositVo> items = page.getRecords().stream()
                .map(deposit -> toCustomerVo(
                        deposit, transactionByTxnId.get(deposit.getTxnId())))
                .toList();
        return PageResult.of(page, items);
    }

    public CustomerDepositVo getDetail(String txnId) {
        DepositRecords records = requireCustomerRecords(txnId);
        return toCustomerVo(records.deposit(), records.transaction());
    }

    public DepositContinueVo continuePayment(String txnId) {
        DepositRecords records = requireCustomerRecords(txnId);
        Preconditions.checkCondition(records.deposit().getStatus() == DepositStatus.PENDING
                        && records.transaction().getStatus()
                        == PaymentTransactionStatus.IN_PROGRESS
                        && records.transaction().getPayUrl() != null,
                messages.get("system.deposit.continue.unavailable"));
        DepositContinueVo result = new DepositContinueVo();
        result.setPayUrl(records.transaction().getPayUrl());
        return result;
    }

    private DepositRecords persistNewRecords(
            DepositBo deposit,
            DepositChannelBo channel,
            String redirectUrl) {
        DuplicateKeyException collision = null;
        for (int attempt = 0; attempt < 3; attempt++) {
            String txnId = IdUtils.generateTxnId();
            deposit.setTxnId(txnId);
            PaymentTransactionBo transaction = buildTransaction(
                    txnId, channel, redirectUrl);
            try {
                return depositPersistenceService.create(deposit, transaction);
            } catch (DuplicateKeyException exception) {
                collision = exception;
                deposit.setId(null);
            }
        }
        throw new UnknownErrorException(
                messages.get("system.deposit.transactionId.failed"), collision);
    }

    private DepositRecords requireCustomerRecords(String txnId) {
        Preconditions.checkArgument(IdUtils.isValidTxnId(txnId),
                messages.get("system.deposit.notFound"));
        CustomerBo customer = customerContextService.requireCurrentCustomer();
        DepositBo deposit = depositRecordService.getCustomerDeposit(txnId, customer.getId());
        PaymentTransactionBo transaction = paymentTransactionService.getByTxnId(txnId, false);
        Preconditions.checkCondition(deposit != null && transaction != null
                        && deposit.getId().equals(transaction.getDepositId()),
                messages.get("system.deposit.notFound"));
        return new DepositRecords(deposit, transaction);
    }

    private CustomerDepositVo toCustomerVo(
            DepositBo deposit,
            PaymentTransactionBo transaction) {
        CustomerDepositVo result = new CustomerDepositVo();
        result.setTxnId(deposit.getTxnId());
        result.setChannelTitle(deposit.getChannelTitle());
        result.setPrincipal(deposit.getPrincipal().setScale(2).toPlainString());
        result.setGift(deposit.getGift().setScale(2).toPlainString());
        result.setCredit(deposit.getCredit().setScale(2).toPlainString());
        result.setStatus(deposit.getStatus());
        result.setCreateTime(deposit.getCreateTime());
        result.setPaidTime(deposit.getPaidTime());
        result.setCanContinue(transaction != null
                && deposit.getStatus() == DepositStatus.PENDING
                && transaction.getStatus() == PaymentTransactionStatus.IN_PROGRESS
                && transaction.getPayUrl() != null);
        return result;
    }

    private DepositChannelStrategy selectStrategy(
            DepositChannelBo channel,
            DepositBo deposit) {
        List<DepositChannelStrategy> matches = new ArrayList<>();
        try {
            for (DepositChannelStrategy strategy : strategies) {
                if (strategy.supportsInitiate(channel, deposit)) {
                    matches.add(strategy);
                }
            }
        } catch (RuntimeException exception) {
            throw new UnknownErrorException(
                    messages.get("system.deposit.strategy.invalid"), exception);
        }
        Preconditions.checkCondition(!matches.isEmpty(),
                messages.get("system.deposit.channel.unsupported"));
        if (matches.size() != 1) {
            throw new UnknownErrorException(messages.get("system.deposit.strategy.invalid"));
        }
        return matches.get(0);
    }

    private DepositBo buildDeposit(
            CustomerBo customer,
            DepositChannelBo channel,
            DepositAmountOptionBo option) {
        DepositBo deposit = new DepositBo();
        deposit.setCustomerId(customer.getId());
        deposit.setChannelId(channel.getId());
        deposit.setChannelTitle(channel.getTitle());
        deposit.setPrincipal(option.getAmount());
        deposit.setGift(option.getGift());
        deposit.setCredit(option.getAmount().add(option.getGift()));
        deposit.setStatus(DepositStatus.PENDING);
        return deposit;
    }

    private PaymentTransactionBo buildTransaction(
            String txnId,
            DepositChannelBo channel,
            String redirectUrl) {
        PaymentTransactionBo transaction = new PaymentTransactionBo();
        transaction.setTxnId(txnId);
        transaction.setChannelId(channel.getId());
        transaction.setStatus(PaymentTransactionStatus.IN_PROGRESS);
        transaction.setRedirectUrl(redirectUrl);
        transaction.setCallbackUrl(buildCallbackUrl(txnId));
        transaction.setChannelTitle(channel.getTitle());
        transaction.setChannelName(channel.getName());
        transaction.setGateway(channel.getGateway());
        transaction.setCode(channel.getCode());
        transaction.setSecret(channel.getSecret());
        return transaction;
    }

    private String validateRedirectUrl(String value) {
        URI uri = parseHttpUrl(value,
                messages.get("system.deposit.redirectUrl.invalid"));
        List<URI> origins = settingService.get(SettingKeys.PAYMENT_REDIRECT_ORIGINS);
        boolean allowed = origins.stream().anyMatch(origin -> sameOrigin(origin, uri));
        Preconditions.checkArgument(allowed,
                messages.get("system.deposit.redirectUrl.notAllowed"));
        return value;
    }

    private String validatePaymentUrl(String value) {
        return parseHttpUrl(value, messages.get("system.deposit.payUrl.invalid")).toString();
    }

    private URI parseHttpUrl(String value, String message) {
        Preconditions.checkArgument(value != null, message);
        Preconditions.checkArgument(!value.isEmpty()
                        && value.length() <= 2048
                        && !ClientBusinessStringRules.hasBoundaryWhitespace(value)
                        && !CONTROL_PATTERN.matcher(value).find(),
                message);
        try {
            URI uri = new URI(value);
            String scheme = uri.getScheme();
            Preconditions.checkArgument(uri.isAbsolute()
                            && uri.getHost() != null
                            && uri.getRawUserInfo() == null
                            && ("http".equalsIgnoreCase(scheme)
                            || "https".equalsIgnoreCase(scheme)),
                    message);
            return uri;
        } catch (URISyntaxException exception) {
            throw new InvalidArgumentException(message, exception);
        }
    }

    private boolean sameOrigin(URI allowed, URI candidate) {
        return allowed.getScheme().equalsIgnoreCase(candidate.getScheme())
                && allowed.getHost().equalsIgnoreCase(candidate.getHost())
                && effectivePort(allowed) == effectivePort(candidate);
    }

    private int effectivePort(URI uri) {
        if (uri.getPort() >= 0) {
            return uri.getPort();
        }
        return "https".equals(uri.getScheme().toLowerCase(Locale.ROOT)) ? 443 : 80;
    }

    private String buildCallbackUrl(String txnId) {
        URI base = paymentProperties.getCallbackBaseUrl();
        Preconditions.checkError(base != null,
                messages.get("system.deposit.callbackUrl.invalid"));
        String prefix = base.toString().replaceAll("/+$", "");
        return parseHttpUrl(prefix + "/payment/callback/" + txnId,
                messages.get("system.deposit.callbackUrl.invalid")).toString();
    }

    private BigDecimal parseAmount(String value) {
        try {
            return DepositAmountRules.parse(value, true);
        } catch (IllegalArgumentException exception) {
            throw new InvalidArgumentException(
                    messages.get("system.deposit.amount.unavailable"), exception);
        }
    }

    private boolean isPaid(DepositRecords records) {
        return records.deposit().getStatus() == DepositStatus.PAID
                && records.transaction().getStatus() == PaymentTransactionStatus.COMPLETED;
    }

    private DepositInitiateVo result(String txnId, DepositStatus status, String payUrl) {
        DepositInitiateVo result = new DepositInitiateVo();
        result.setTxnId(txnId);
        result.setStatus(status);
        result.setPayUrl(payUrl);
        return result;
    }
}
