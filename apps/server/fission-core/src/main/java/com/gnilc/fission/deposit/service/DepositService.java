package com.gnilc.fission.deposit.service;

import com.gnilc.common.utils.DecimalUtils;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.exception.UnknownErrorException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.common.utils.StringRules;
import com.gnilc.fission.context.UserContextService;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.service.CustomerContextService;
import com.gnilc.fission.deposit.dao.DepositDao;
import com.gnilc.fission.deposit.entity.bo.DepositAmountOptionBo;
import com.gnilc.fission.deposit.entity.bo.DepositBo;
import com.gnilc.fission.deposit.entity.dto.DepositCompletionDto;
import com.gnilc.fission.deposit.entity.dto.DepositInitiateDto;
import com.gnilc.fission.deposit.entity.dto.DepositQueryDto;
import com.gnilc.fission.deposit.entity.dto.DepositSummaryQueryDto;
import com.gnilc.fission.deposit.entity.enums.DepositStatus;
import com.gnilc.fission.deposit.entity.vo.DepositContinueVo;
import com.gnilc.fission.deposit.entity.vo.DepositDetailVo;
import com.gnilc.fission.deposit.entity.vo.DepositInitiateVo;
import com.gnilc.fission.deposit.entity.vo.DepositSummaryVo;
import com.gnilc.fission.deposit.entity.vo.DepositVo;
import com.gnilc.fission.payment.PaymentTransactionNumbers;
import com.gnilc.fission.payment.entity.bo.PaymentChannelBo;
import com.gnilc.fission.payment.entity.bo.PaymentTransactionBo;
import com.gnilc.fission.payment.entity.enums.PaymentCompletionSource;
import com.gnilc.fission.payment.entity.enums.PaymentOperation;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionOutcome;
import com.gnilc.fission.payment.entity.enums.PaymentSubTransactionType;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionStatus;
import com.gnilc.fission.payment.entity.enums.PaymentTransactionType;
import com.gnilc.fission.payment.service.PaymentChannelService;
import com.gnilc.fission.payment.service.PaymentSubTransactionApplication;
import com.gnilc.fission.payment.service.PaymentSubTransactionResult;
import com.gnilc.fission.payment.service.PaymentSubTransactionStatus;
import com.gnilc.fission.payment.service.PaymentTransactionService;
import com.gnilc.fission.payment.service.ProviderCallbackUrlFactory;
import com.gnilc.fission.payment.service.VerifiedPaymentSubTransaction;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategy;
import com.gnilc.fission.payment.strategy.PaymentChannelStrategyRegistry;
import com.gnilc.fission.payment.strategy.collection.CollectionChannelConfig;
import com.gnilc.fission.payment.strategy.collection.CollectionInitiationRequest;
import com.gnilc.fission.payment.strategy.collection.CollectionInitiationResult;
import com.gnilc.fission.payment.strategy.exception.PaymentInitiationException;
import com.gnilc.fission.setting.SettingKeys;
import com.gnilc.fission.setting.service.SettingService;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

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
    private final PaymentChannelStrategyRegistry strategies;
    private final ProviderCallbackUrlFactory callbackUrls;
    private final Clock clock;
    private final I18nMessageService i18nMessageService;
    private final DepositDao depositDao;
    private final PaymentSubTransactionApplication subTransactions;
    private final UserContextService userContextService;

    public DepositService(
            CustomerContextService customerContextService,
            DepositAmountOptionService depositAmountOptionService,
            PaymentChannelService paymentChannelService,
            DepositPersistenceService depositPersistenceService,
            DepositRecordService depositRecordService,
            PaymentTransactionService paymentTransactionService,
            SettingService settingService,
            PaymentChannelStrategyRegistry strategies,
            ProviderCallbackUrlFactory callbackUrls,
            Clock clock,
            I18nMessageService i18nMessageService,
            DepositDao depositDao,
            PaymentSubTransactionApplication subTransactions,
            UserContextService userContextService) {
        this.customerContextService = customerContextService;
        this.depositAmountOptionService = depositAmountOptionService;
        this.paymentChannelService = paymentChannelService;
        this.depositPersistenceService = depositPersistenceService;
        this.depositRecordService = depositRecordService;
        this.paymentTransactionService = paymentTransactionService;
        this.settingService = settingService;
        this.strategies = strategies;
        this.callbackUrls = callbackUrls;
        this.clock = clock;
        this.i18nMessageService = i18nMessageService;
        this.depositDao = depositDao;
        this.subTransactions = subTransactions;
        this.userContextService = userContextService;
    }

    /**
     * 创建充值与交易快照后执行代收外呼，再在短事务中保存发起结果。
     * <p>此编排不应跨 Provider I/O 持有调用方数据库事务。回调可能先于同步结果完成充值，
     * 因此以重新读取的状态为准。仅处理已识别的发起异常；系统异常保持失败并交给既有错误出口。</p>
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
            PaymentChannelStrategy strategy = strategies.require(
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
            // 这里只关闭本地待处理发起状态；发起异常不能证明 Provider 从未收款。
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

    /** 查询当前 Customer 的 Deposit 摘要。 */
    public PageResult<DepositSummaryVo> getSummaryPage(DepositSummaryQueryDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.deposit.query.required"));
        CustomerBo customer = customerContextService.requireCurrentCustomer();
        IPage<DepositBo> page = depositRecordService.getCustomerPage(
                customer.getId(), dto.getStatus(), dto.getPage());
        List<Long> depositIds = page.getRecords().stream()
                .map(DepositBo::getId)
                .toList();
        Map<Long, PaymentTransactionBo> transactionByDepositId =
                paymentTransactionService.getCollectionsByDepositIds(depositIds)
                        .stream()
                        .collect(Collectors.toMap(
                                PaymentTransactionBo::getRefId,
                                Function.identity()));
        List<DepositSummaryVo> items = page.getRecords().stream()
                .map(deposit -> toSummaryVo(
                        deposit, transactionByDepositId.get(deposit.getId())))
                .toList();
        return PageResult.of(page, items);
    }

    /** 查询属于当前 Customer 的 Deposit 摘要。 */
    public DepositSummaryVo getSummary(String transactionNo) {
        DepositRecords records = requireCustomerRecords(transactionNo);
        return toSummaryVo(records.getDeposit(), records.getTransaction());
    }

    /** 打开属于当前客户且仍可继续付款的已有收银台，不创建新交易或再次调用 Provider 发起。 */
    public DepositContinueVo continuePayment(String transactionNo) {
        DepositRecords records = requireCustomerRecords(transactionNo);
        Preconditions.checkCondition(canContinue(
                        records.getDeposit(), records.getTransaction()),
                i18nMessageService.get("system.deposit.continue.unavailable"));
        DepositContinueVo result = new DepositContinueVo();
        result.setCheckoutUrl(records.getTransaction().getCheckoutUrl());
        return result;
    }

    /**
     * 原子持久化充值及代收交易；交易号碰撞时最多换号重试三次。
     * <p>失败事务已回滚，但内存对象可能保留生成的充值主键，重试前需要清空该值。</p>
     */
    private DepositRecords persistNewRecords(
            DepositBo deposit,
            PaymentChannelBo channel,
            URI redirectUrl) {
        DuplicateKeyException collision = null;
        for (int attempt = 0; attempt < 3; attempt++) {
            String transactionNo = PaymentTransactionNumbers.generate();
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
        Preconditions.checkArgument(PaymentTransactionNumbers.isValidFormat(transactionNo),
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

    private DepositSummaryVo toSummaryVo(
            DepositBo deposit,
            PaymentTransactionBo transaction) {
        DepositSummaryVo result = new DepositSummaryVo();
        if (transaction != null) {
            result.setTransactionNo(transaction.getTransactionNo());
            result.setChannelTitle(transaction.getChannelTitle());
        }
        BigDecimal paidAmount = deposit.getPaidAmount();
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
        deposit.setPaidAmount(BigDecimal.ZERO);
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
        transaction.setCallbackUrl(callbackUrls.create(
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
                        && !StringRules.hasEdgeWhitespace(value)
                        && !CONTROL_PATTERN.matcher(value).find(),
                i18nMessageService.get("system.deposit.initiate.failed"));
        return value;
    }

    private URI parseHttpUrl(String value, String message) {
        Preconditions.checkArgument(value != null, message);
        Preconditions.checkArgument(!value.isEmpty()
                        && value.length() <= 2048
                        && !StringRules.hasEdgeWhitespace(value)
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
            if (value == null || !value.matches("(?:0|[1-9][0-9]{0,16})(?:\\.[0-9]+)?")) {
                throw new IllegalArgumentException("Invalid Deposit amount");
            }
            BigDecimal amount = new BigDecimal(value);
            if (amount.signum() <= 0 || !DecimalUtils.hasAtMostDecimalPlaces(amount)) {
                throw new IllegalArgumentException("Invalid Deposit amount");
            }
            return amount;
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

    /** 继续付款取决于尚未达到本金、交易未关闭或失败及已有收银台；不能只检查充值是否 PENDING。 */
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

    public PageResult<DepositVo> getPage(DepositQueryDto dto) {
        validateQuery(dto);
        IPage<DepositVo> page = depositDao.selectDepositPage(
                dto.getPage(), dto);
        return PageResult.of(page);
    }

    public DepositDetailVo getDetail(String transactionNo) {
        Preconditions.checkArgument(PaymentTransactionNumbers.isValidFormat(transactionNo),
                i18nMessageService.get("system.deposit.notFound"));
        DepositDetailVo result = depositDao.selectDepositDetail(transactionNo);
        Preconditions.checkCondition(result != null,
                i18nMessageService.get("system.deposit.notFound"));
        return result;
    }

    /** 将人工确认转换为无 Provider 付款编号的 INITIAL 结果，复用支付应用的幂等、入账和审计规则。 */
    public void complete(String transactionNo, DepositCompletionDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.deposit.completion.required"));
        BigDecimal amount;
        try {
            String value = dto.getProviderAmount();
            if (value == null || !value.matches("(?:0|[1-9][0-9]{0,16})(?:\\.[0-9]+)?")) {
                throw new IllegalArgumentException("Invalid Collection amount");
            }
            amount = new BigDecimal(value);
            if (amount.signum() <= 0 || !DecimalUtils.hasAtMostDecimalPlaces(amount, 6)) {
                throw new IllegalArgumentException("Invalid Collection amount");
            }
        } catch (IllegalArgumentException exception) {
            throw new InvalidArgumentException(
                    i18nMessageService.get(
                            "system.deposit.completion.amount.invalid"),
                    exception);
        }
        String reason = dto.getReason();
        Preconditions.checkArgument(reason != null
                        && !reason.isEmpty()
                        && reason.codePointCount(0, reason.length()) <= 500
                        && !StringRules.hasEdgeWhitespace(
                        reason),
                i18nMessageService.get(
                        "system.deposit.completion.reason.invalid"));
        PaymentTransactionBo transaction = paymentTransactionService.getByTransactionNo(
                transactionNo, false);
        DepositBo deposit = transaction == null
                || transaction.getType() != PaymentTransactionType.DEPOSIT
                ? null
                : depositRecordService.getById(transaction.getRefId(), false);
        Preconditions.checkCondition(deposit != null,
                i18nMessageService.get("system.deposit.notFound"));
        Long adminId = userContextService.getUserId();
        Preconditions.checkError(adminId != null && adminId > 0,
                "Current Admin User is missing");
        PaymentSubTransactionResult result = subTransactions.apply(
                new VerifiedPaymentSubTransaction(
                PaymentOperation.COLLECTION,
                transactionNo,
                PaymentSubTransactionType.INITIAL,
                PaymentSubTransactionOutcome.SUCCEEDED,
                transaction.getProviderTransactionNo(),
                null,
                amount,
                PaymentCompletionSource.ADMIN,
                adminId,
                reason));
        Preconditions.checkCondition(
                result.getStatus() != PaymentSubTransactionStatus.CONFLICT,
                i18nMessageService.get("system.deposit.state.conflict"));
    }

    private void validateQuery(DepositQueryDto dto) {
        Preconditions.checkArgument(dto != null,
                i18nMessageService.get("system.deposit.query.required"));
        Preconditions.checkArgument((dto.getDialCode() == null) == (dto.getPhone() == null),
                i18nMessageService.get("system.customer.phone.complete.required"));
        validateAmount(dto.getPrincipalMin());
        validateAmount(dto.getPrincipalMax());
        Preconditions.checkArgument(dto.getPrincipalMin() == null
                        || dto.getPrincipalMax() == null
                        || dto.getPrincipalMax().compareTo(dto.getPrincipalMin()) >= 0,
                i18nMessageService.get("system.deposit.principal.range.invalid"));
        validateRange(dto.getCreatedFrom(), dto.getCreatedTo());
        validateRange(dto.getPaidFrom(), dto.getPaidTo());
    }

    private void validateAmount(BigDecimal amount) {
        Preconditions.checkArgument(amount == null
                        || amount.signum() >= 0
                        && DecimalUtils.hasAtMostDecimalPlaces(amount),
                i18nMessageService.get("system.deposit.principal.range.invalid"));
    }

    private void validateRange(Instant from, Instant to) {
        Preconditions.checkArgument(from == null || to == null || !from.isAfter(to),
                i18nMessageService.get("system.deposit.time.range.invalid"));
    }
}
