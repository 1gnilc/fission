package com.gnilc.fission.deposit.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.exception.UnknownErrorException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.service.CustomerContextService;
import com.gnilc.fission.deposit.DepositAmountRules;
import com.gnilc.fission.deposit.entity.bo.DepositAmountOptionBo;
import com.gnilc.fission.deposit.entity.bo.DepositBo;
import com.gnilc.fission.deposit.entity.dto.DepositInitiateDto;
import com.gnilc.fission.deposit.entity.dto.DepositPageDto;
import com.gnilc.fission.deposit.entity.enums.DepositStatus;
import com.gnilc.fission.deposit.entity.vo.CustomerDepositVo;
import com.gnilc.fission.deposit.entity.vo.DepositContinueVo;
import com.gnilc.fission.deposit.entity.vo.DepositInitiateVo;
import com.gnilc.fission.payment.entity.bo.PaymentChannelBo;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
import com.gnilc.fission.payment.service.PaymentChannelService;
import com.gnilc.fission.payment.service.ProviderCallbackUrlFactory;
import com.gnilc.fission.payment.service.PaymentTransactionService;
import com.gnilc.fission.payment.strategy.collection.CollectionChannelConfig;
import com.gnilc.fission.payment.strategy.collection.CollectionInitiationRequest;
import com.gnilc.fission.payment.strategy.collection.CollectionInitiationResult;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategy;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategyRegistry;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationException;
import com.gnilc.fission.setting.SettingKeys;
import com.gnilc.fission.setting.service.SettingService;
import com.gnilc.fission.utils.ClientBusinessStringRules;
import com.gnilc.fission.utils.FinancialAmountRules;
import com.gnilc.fission.utils.IdUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class DepositService {
    private static final Logger LOGGER = LoggerFactory.getLogger(
            DepositService.class);
    private static final Pattern CONTROL_PATTERN = Pattern.compile("[\\p{Cc}\\p{Cf}]");

    private final CustomerContextService customerContextService;
    private final DepositAmountOptionService depositAmountOptionService;
    private final PaymentChannelService paymentChannelService;
    private final DepositPersistenceService depositPersistenceService;
    private final DepositRecordService depositRecordService;
    private final PaymentTransactionService paymentTransactionService;
    private final SettingService settingService;
    private final PaymentChannelStrategyRegistry paymentChannelStrategyRegistry;
    private final ProviderCallbackUrlFactory providerCallbackUrlFactory;
    private final Clock clock;
    private final I18nMessageService i18nMessageService;

    public DepositService(
            CustomerContextService customerContextService,
            DepositAmountOptionService depositAmountOptionService,
            PaymentChannelService paymentChannelService,
            DepositPersistenceService depositPersistenceService,
            DepositRecordService depositRecordService,
            PaymentTransactionService paymentTransactionService,
            SettingService settingService,
            PaymentChannelStrategyRegistry paymentChannelStrategyRegistry,
            ProviderCallbackUrlFactory providerCallbackUrlFactory,
            Clock clock,
            I18nMessageService i18nMessageService) {
        this.customerContextService = customerContextService;
        this.depositAmountOptionService = depositAmountOptionService;
        this.paymentChannelService = paymentChannelService;
        this.depositPersistenceService = depositPersistenceService;
        this.depositRecordService = depositRecordService;
        this.paymentTransactionService = paymentTransactionService;
        this.settingService = settingService;
        this.paymentChannelStrategyRegistry = paymentChannelStrategyRegistry;
        this.providerCallbackUrlFactory = providerCallbackUrlFactory;
        this.clock = clock;
        this.i18nMessageService = i18nMessageService;
    }

    /**
     * 创建充值记录并拉起代收。只有 Strategy 识别出的发起失败才关闭本地记录；
     * 数据库等系统异常保持原异常语义，不伪装成支付失败。
     */
    public DepositInitiateVo initiate(DepositInitiateDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.deposit.initiate.required"));
        BigDecimal amount = parseAmount(dto.getAmount());
        DepositAmountOptionBo option = depositAmountOptionService.getByAmount(amount);
        Preconditions.checkArgument(option != null,
                i18nMessageService.get("system.deposit.amount.unavailable"));
        PaymentChannelBo channel = paymentChannelService.getEnabled(
                dto.getPaymentChannelId());
        Preconditions.checkArgument(channel != null,
                i18nMessageService.get("system.deposit.paymentChannel.unavailable"));
        URI redirectUrl = validateRedirectUrl(dto.getRedirectUrl());
        CustomerBo customer = customerContextService.requireCurrentCustomer();

        DepositBo deposit = buildDeposit(customer, option);
        DepositRecords records = persistNewRecords(deposit, channel, redirectUrl);

        try {
            PaymentChannelStrategy strategy = paymentChannelStrategyRegistry.require(
                    channel.getProvider());
            CollectionInitiationResult initiated = strategy.initiateCollection(
                    initiationRequest(records.getTransaction()));
            URI checkoutUrl = validateCheckoutUrl(
                    initiated.getCheckoutUrl());
            String providerTransactionNo = validateProviderTransactionNo(
                    initiated.getProviderTransactionNo());
            DepositRecords updated = depositPersistenceService.completeInitiation(
                    records, checkoutUrl.toString(), providerTransactionNo);
            if (isPaid(updated)) {
                return result(updated.getTransaction().getTransactionNo(),
                        DepositStatus.PAID, null);
            }
            return result(updated.getTransaction().getTransactionNo(),
                    DepositStatus.PENDING, checkoutUrl.toString());
        } catch (PaymentInitiationException exception) {
            // 已识别的非成功结果结束本次充值发起，避免返回空结果或伪成功。
            if (depositPersistenceService.closeInitiation(records)) {
                LOGGER.warn(
                        "Collection initiation closed: transactionNo={}, failure={}",
                        records.getTransaction().getTransactionNo(),
                        exception.getClass().getSimpleName());
                throw new UnknownErrorException(
                        i18nMessageService.get("system.deposit.initiate.failed"), exception);
            }
            // Callback 可能先一步完成交易；关闭失败后必须重新读取最终事实。
            DepositRecords current = depositPersistenceService.getRecords(
                    records.getTransaction().getTransactionNo());
            if (isPaid(current)) {
                return result(current.getTransaction().getTransactionNo(),
                        DepositStatus.PAID, null);
            }
            throw new UnknownErrorException(
                    i18nMessageService.get("system.deposit.state.conflict"), exception);
        }
    }

    public PageResult<CustomerDepositVo> getPage(DepositPageDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.deposit.query.required"));
        CustomerBo customer = customerContextService.requireCurrentCustomer();
        IPage<?> requested = dto.getPage();
        IPage<DepositBo> page = depositRecordService.getCustomerPage(
                customer.getId(), dto.getStatus(),
                requested.getCurrent(), requested.getSize());
        List<Long> depositIds = page.getRecords().stream()
                .map(DepositBo::getId)
                .toList();
        Map<Long, PaymentTransactionBo> transactionByDepositId =
                paymentTransactionService.getCollectionsByDepositIds(depositIds)
                        .stream()
                        .collect(Collectors.toMap(
                                PaymentTransactionBo::getRefId,
                                Function.identity()));
        List<CustomerDepositVo> items = page.getRecords().stream()
                .map(deposit -> toCustomerVo(
                        deposit, transactionByDepositId.get(deposit.getId())))
                .toList();
        return PageResult.of(page, items);
    }

    public CustomerDepositVo getDetail(String transactionNo) {
        DepositRecords records = requireCustomerRecords(transactionNo);
        return toCustomerVo(records.getDeposit(), records.getTransaction());
    }

    public DepositContinueVo continuePayment(String transactionNo) {
        DepositRecords records = requireCustomerRecords(transactionNo);
        Preconditions.checkCondition(canContinue(
                        records.getDeposit(), records.getTransaction()),
                i18nMessageService.get("system.deposit.continue.unavailable"));
        DepositContinueVo result = new DepositContinueVo();
        result.setCheckoutUrl(records.getTransaction().getCheckoutUrl());
        return result;
    }

    private DepositRecords persistNewRecords(
            DepositBo deposit,
            PaymentChannelBo channel,
            URI redirectUrl) {
        DuplicateKeyException collision = null;
        for (int attempt = 0; attempt < 3; attempt++) {
            String transactionNo = IdUtils.generateTransactionNo();
            PaymentTransactionBo transaction = buildTransaction(
                    transactionNo, channel, deposit.getPrincipal(), redirectUrl);
            try {
                return depositPersistenceService.create(deposit, transaction);
            } catch (DuplicateKeyException exception) {
                collision = exception;
                deposit.setId(null);
            }
        }
        throw new UnknownErrorException(
                i18nMessageService.get("system.deposit.transactionNo.failed"), collision);
    }

    private DepositRecords requireCustomerRecords(String transactionNo) {
        Preconditions.checkArgument(IdUtils.isValidTransactionNo(transactionNo),
                i18nMessageService.get("system.deposit.notFound"));
        PaymentTransactionBo transaction = paymentTransactionService
                .getByTransactionNo(transactionNo, false);
        CustomerBo customer = customerContextService.requireCurrentCustomer();
        DepositBo deposit = transaction == null
                || transaction.getType() != PaymentTransactionType.DEPOSIT
                ? null
                : depositRecordService.getCustomerDeposit(
                        transaction.getRefId(), customer.getId());
        Preconditions.checkCondition(deposit != null,
                i18nMessageService.get("system.deposit.notFound"));
        return new DepositRecords(deposit, transaction);
    }

    private CustomerDepositVo toCustomerVo(
            DepositBo deposit,
            PaymentTransactionBo transaction) {
        CustomerDepositVo result = new CustomerDepositVo();
        if (transaction != null) {
            result.setTransactionNo(transaction.getTransactionNo());
            result.setChannelTitle(transaction.getChannelTitle());
        }
        BigDecimal paidAmount = FinancialAmountRules.normalizeStorage(
                deposit.getPaidAmount());
        BigDecimal credit = paidAmount.compareTo(deposit.getPrincipal()) >= 0
                ? paidAmount.add(deposit.getGift()) : paidAmount;
        result.setPrincipal(deposit.getPrincipal());
        result.setGift(deposit.getGift());
        result.setPaidAmount(paidAmount);
        result.setCredit(credit);
        result.setStatus(deposit.getStatus());
        result.setCreateTime(deposit.getCreateTime());
        result.setPaidTime(deposit.getPaidTime());
        result.setCanContinue(canContinue(deposit, transaction));
        return result;
    }

    private DepositBo buildDeposit(
            CustomerBo customer,
            DepositAmountOptionBo option) {
        DepositBo deposit = new DepositBo();
        deposit.setCustomerId(customer.getId());
        deposit.setPrincipal(option.getAmount());
        deposit.setGift(option.getGift());
        deposit.setPaidAmount(FinancialAmountRules.normalizeStorage(
                BigDecimal.ZERO));
        deposit.setStatus(DepositStatus.PENDING);
        return deposit;
    }

    private PaymentTransactionBo buildTransaction(
            String transactionNo,
            PaymentChannelBo channel,
            BigDecimal amount,
            URI redirectUrl) {
        PaymentTransactionBo transaction = new PaymentTransactionBo();
        transaction.setType(PaymentTransactionType.DEPOSIT);
        transaction.setOperation(PaymentOperation.COLLECTION);
        transaction.setTransactionNo(transactionNo);
        transaction.setStatus(PaymentTransactionStatus.IN_PROGRESS);
        transaction.setAmount(amount);
        transaction.setInitiatedAt(clock.instant().truncatedTo(ChronoUnit.SECONDS));
        transaction.setCollectionRedirectUrl(redirectUrl.toString());
        transaction.setCallbackUrl(providerCallbackUrlFactory.create(
                PaymentOperation.COLLECTION, transactionNo).toString());
        transaction.setPaymentChannelId(channel.getId());
        transaction.setChannelTitle(channel.getTitle());
        transaction.setProvider(channel.getProvider());
        transaction.setProviderChannelCode(channel.getProviderChannelCode());
        transaction.setAppId(channel.getAppId());
        transaction.setMchId(channel.getMchId());
        transaction.setEndpoint(channel.getCollectionEndpoint());
        transaction.setSecret(channel.getCollectionSecret());
        return transaction;
    }

    private CollectionInitiationRequest initiationRequest(
            PaymentTransactionBo transaction) {
        CollectionChannelConfig config = new CollectionChannelConfig(
                transaction.getMchId(),
                transaction.getAppId(),
                transaction.getProviderChannelCode(),
                URI.create(transaction.getEndpoint()),
                transaction.getSecret());
        return new CollectionInitiationRequest(
                config,
                transaction.getTransactionNo(),
                transaction.getAmount(),
                transaction.getInitiatedAt(),
                URI.create(transaction.getCallbackUrl()),
                URI.create(transaction.getCollectionRedirectUrl()),
                "Deposit " + transaction.getTransactionNo());
    }

    private URI validateRedirectUrl(String value) {
        URI uri = parseHttpUrl(value,
                i18nMessageService.get("system.deposit.redirectUrl.invalid"));
        List<URI> origins = settingService.get(SettingKeys.PAYMENT_REDIRECT_ORIGINS);
        boolean allowed = origins.stream().anyMatch(origin -> sameOrigin(origin, uri));
        Preconditions.checkArgument(allowed,
                i18nMessageService.get("system.deposit.redirectUrl.notAllowed"));
        return uri;
    }

    private URI validateCheckoutUrl(URI uri) {
        Preconditions.checkError(uri != null
                        && uri.isAbsolute()
                        && "https".equalsIgnoreCase(uri.getScheme())
                        && uri.getHost() != null
                        && uri.getRawUserInfo() == null,
                i18nMessageService.get("system.deposit.checkoutUrl.invalid"));
        return uri;
    }

    private String validateProviderTransactionNo(String value) {
        Preconditions.checkError(value != null
                        && !value.isEmpty()
                        && value.codePointCount(0, value.length()) <= 191
                        && !ClientBusinessStringRules.hasBoundaryWhitespace(value)
                        && !CONTROL_PATTERN.matcher(value).find(),
                i18nMessageService.get("system.deposit.initiate.failed"));
        return value;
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

    private BigDecimal parseAmount(String value) {
        try {
            return DepositAmountRules.parse(value, true);
        } catch (IllegalArgumentException exception) {
            throw new InvalidArgumentException(
                    i18nMessageService.get("system.deposit.amount.unavailable"), exception);
        }
    }

    private boolean isPaid(DepositRecords records) {
        return records.getDeposit().getStatus() == DepositStatus.PAID
                && records.getTransaction().getStatus()
                == PaymentTransactionStatus.COMPLETED;
    }

    private boolean canContinue(
            DepositBo deposit,
            PaymentTransactionBo transaction) {
        return deposit != null
                && transaction != null
                && deposit.getPaidAmount() != null
                && deposit.getPrincipal() != null
                && deposit.getPaidAmount().compareTo(deposit.getPrincipal()) < 0
                && transaction.getStatus() != PaymentTransactionStatus.CLOSED
                && transaction.getStatus() != PaymentTransactionStatus.FAILED
                && transaction.getCheckoutUrl() != null;
    }

    private DepositInitiateVo result(
            String transactionNo,
            DepositStatus status,
            String checkoutUrl) {
        DepositInitiateVo result = new DepositInitiateVo();
        result.setTransactionNo(transactionNo);
        result.setStatus(status);
        result.setCheckoutUrl(checkoutUrl);
        return result;
    }
}
