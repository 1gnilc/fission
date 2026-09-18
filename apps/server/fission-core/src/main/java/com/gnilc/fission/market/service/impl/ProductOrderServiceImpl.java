package com.gnilc.fission.market.service.impl;

import com.gnilc.common.utils.DecimalUtils;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.entity.enums.PasswordVerifyResult;
import com.gnilc.fission.customer.service.CustomerContextService;
import com.gnilc.fission.customer.service.CustomerPaymentPasswordService;
import com.gnilc.fission.customer.service.CustomerService;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import com.gnilc.fission.finance.service.CustomerBalanceMovementService;
import com.gnilc.fission.market.dao.ProductOrderDao;
import com.gnilc.fission.market.entity.bo.ProductBo;
import com.gnilc.fission.market.entity.bo.ProductLedgerBo;
import com.gnilc.fission.market.entity.bo.ProductOrderBo;
import com.gnilc.fission.market.entity.dto.ProductCompleteWorkDto;
import com.gnilc.fission.market.entity.dto.ProductLedgerPageDto;
import com.gnilc.fission.market.entity.dto.ProductOrderPageDto;
import com.gnilc.fission.market.entity.dto.ProductPurchaseDto;
import com.gnilc.fission.market.entity.dto.ProductTransferOutDto;
import com.gnilc.fission.market.entity.enums.ProductLedgerType;
import com.gnilc.fission.market.entity.enums.ProductOrderStatus;
import com.gnilc.fission.market.entity.enums.ProductStatus;
import com.gnilc.fission.market.entity.vo.ProductCustomerSummaryVo;
import com.gnilc.fission.market.entity.vo.ProductLedgerVo;
import com.gnilc.fission.market.entity.vo.ProductOrderBalanceVo;
import com.gnilc.fission.market.entity.vo.ProductOrderVo;
import com.gnilc.fission.market.entity.vo.ProductVo;
import com.gnilc.fission.market.entity.vo.WorkConfigVo;
import com.gnilc.fission.market.service.ProductLedgerService;
import com.gnilc.fission.market.service.ProductOrderService;
import com.gnilc.fission.market.service.ProductService;
import com.gnilc.fission.setting.service.SettingService;
import com.gnilc.fission.setting.service.WorkSchedule;
import com.google.common.util.concurrent.Striped;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.locks.Lock;

/** 通过事务、产品行锁和订单条件更新协调购买、工作收益及余额转移。 */
@Service
public class ProductOrderServiceImpl extends ServiceImpl<ProductOrderDao, ProductOrderBo>
        implements ProductOrderService {
    private static final BigDecimal MIN_AMOUNT = new BigDecimal("0.01");

    private final Striped<Lock> locks;
    private final ProductService productService;
    private final ProductLedgerService productLedgerService;
    private final CustomerContextService customerContextService;
    private final CustomerPaymentPasswordService paymentPasswordService;
    private final CustomerService customerService;
    private final CustomerBalanceMovementService balanceMovements;
    private final SettingService settingService;
    private final TransactionTemplate transactionTemplate;
    private final I18nMessageService i18nMessageService;
    private final Clock clock;

    public ProductOrderServiceImpl(
            ProductService productService,
            ProductLedgerService productLedgerService,
            CustomerContextService customerContextService,
            CustomerPaymentPasswordService paymentPasswordService,
            CustomerService customerService,
            CustomerBalanceMovementService balanceMovements,
            SettingService settingService,
            TransactionTemplate transactionTemplate,
            I18nMessageService i18nMessageService,
            Clock clock) {
        this.locks = Striped.lock(1024);
        this.productService = productService;
        this.productLedgerService = productLedgerService;
        this.customerContextService = customerContextService;
        this.paymentPasswordService = paymentPasswordService;
        this.customerService = customerService;
        this.balanceMovements = balanceMovements;
        this.settingService = settingService;
        this.transactionTemplate = transactionTemplate;
        this.i18nMessageService = i18nMessageService;
        this.clock = clock;
    }

    @Override
    public ProductOrderVo purchase(ProductPurchaseDto dto) {
        Preconditions.checkArgument(dto != null && dto.getProductId() != null && dto.getProductId() > 0,
                i18nMessageService.get("system.market.product.selection.required"));
        CustomerBo customer = customerContextService.requireCurrentCustomer();
        // 分段锁减少同一进程内的重复购买竞争；跨实例仍由事务内的产品行锁串行化检查。
        Lock lock = locks.get(Objects.hash(customer.getId(), dto.getProductId()));
        lock.lock();
        try {
            return transactionTemplate.execute(status -> purchaseInTransaction(dto));
        } finally {
            lock.unlock();
        }
    }

    @Override
    public ProductOrderVo completeWork(ProductCompleteWorkDto dto) {
        Preconditions.checkArgument(dto != null && dto.getOrderId() != null && dto.getOrderId() > 0,
                i18nMessageService.get("system.market.order.selection.required"));
        try {
            return transactionTemplate.execute(status -> completeWorkInTransaction(dto.getOrderId()));
        } catch (DataIntegrityViolationException exception) {
            throw new IllegalConditionException(i18nMessageService.get("system.market.order.work.completed"), exception);
        }
    }

    @Override
    public void transferOut(ProductTransferOutDto dto) {
        Preconditions.checkArgument(dto != null && dto.getOrderId() != null && dto.getOrderId() > 0,
                i18nMessageService.get("system.market.order.selection.required"));
        Preconditions.checkArgument(validTransferAmount(dto.getAmount()),
                i18nMessageService.get("system.market.order.transfer.amount.invalid"));
        transactionTemplate.executeWithoutResult(status -> transferOutInTransaction(dto));
    }

    @Override
    public PageResult<ProductOrderVo> pageOrders(ProductOrderPageDto dto) {
        ProductOrderPageDto query = dto == null ? new ProductOrderPageDto() : dto;
        CustomerBo customer = customerContextService.requireCurrentCustomer();
        IPage<ProductOrderBo> page = lambdaQuery()
                .eq(ProductOrderBo::getCustomerId, customer.getId())
                .eq(query.getProductId() != null, ProductOrderBo::getProductId, query.getProductId())
                .orderByDesc(ProductOrderBo::getCreateTime)
                .orderByDesc(ProductOrderBo::getId)
                .page(query.getPage());
        Map<Long, ProductVo> products = productService.findVoByIds(
                page.getRecords().stream().map(ProductOrderBo::getProductId).toList());
        Instant now = clock.instant();
        return PageResult.of(page, page.getRecords().stream()
                .map(order -> toVo(order, products.get(order.getProductId()), now))
                .toList());
    }

    @Override
    public PageResult<ProductLedgerVo> pageLedgers(ProductLedgerPageDto dto) {
        ProductLedgerPageDto query = dto == null ? new ProductLedgerPageDto() : dto;
        CustomerBo customer = customerContextService.requireCurrentCustomer();
        IPage<ProductLedgerBo> page = productLedgerService.lambdaQuery()
                .eq(ProductLedgerBo::getCustomerId, customer.getId())
                .eq(query.getProductId() != null, ProductLedgerBo::getProductId, query.getProductId())
                .eq(query.getOrderId() != null, ProductLedgerBo::getOrderId, query.getOrderId())
                .eq(query.getType() != null, ProductLedgerBo::getType, query.getType())
                .orderByDesc(ProductLedgerBo::getCreateTime)
                .orderByDesc(ProductLedgerBo::getId)
                .page(query.getPage());
        Map<Long, ProductVo> products = productService.findVoByIds(
                page.getRecords().stream().map(ProductLedgerBo::getProductId).toList());
        return PageResult.of(page, page.getRecords().stream()
                .map(ledger -> toVo(ledger, products.get(ledger.getProductId())))
                .toList());
    }

    @Override
    public List<ProductCustomerSummaryVo> getProductSummaries() {
        CustomerBo customer = customerContextService.requireCurrentCustomer();
        List<ProductOrderBo> orders = lambdaQuery()
                .eq(ProductOrderBo::getCustomerId, customer.getId())
                .orderByAsc(ProductOrderBo::getId)
                .list();
        if (orders.isEmpty()) return List.of();

        WorkSchedule workSchedule = settingService.getWorkSchedule();
        Instant now = clock.instant();
        LocalDate today = workSchedule.getWorkDate(now);
        LocalDate yesterday = today.minusDays(1);
        Map<Long, BigDecimal> yesterdayByProduct = new LinkedHashMap<>();
        productLedgerService.lambdaQuery()
                .eq(ProductLedgerBo::getCustomerId, customer.getId())
                .eq(ProductLedgerBo::getType, ProductLedgerType.EARNING)
                .eq(ProductLedgerBo::getWorkDate, yesterday)
                .list()
                .forEach(ledger -> yesterdayByProduct.merge(
                        ledger.getProductId(), ledger.getAmount(), BigDecimal::add));

        Map<Long, List<ProductOrderBo>> ordersByProduct = new LinkedHashMap<>();
        orders.forEach(order -> ordersByProduct
                .computeIfAbsent(order.getProductId(), ignored -> new ArrayList<>())
                .add(order));
        return ordersByProduct.entrySet().stream().map(entry -> {
            ProductCustomerSummaryVo summary = new ProductCustomerSummaryVo();
            summary.setProductId(entry.getKey());
            summary.setEarningBalance(entry.getValue().stream()
                    .map(ProductOrderBo::getEarningBalance).reduce(BigDecimal.ZERO, BigDecimal::add));
            summary.setEarnedAmount(entry.getValue().stream()
                    .map(ProductOrderBo::getEarnedAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
            summary.setYesterdayEarnings(yesterdayByProduct.getOrDefault(entry.getKey(), BigDecimal.ZERO));
            ProductOrderBo active = entry.getValue().stream()
                    .filter(order -> !now.isBefore(order.getStartTime()) && now.isBefore(order.getEndTime()))
                    .findFirst()
                    .orElse(null);
            summary.setActiveOrderId(active == null ? null : active.getId());
            summary.setWorkCompletedToday(active != null
                    && active.getLastEarningDate() != null
                    && !today.isAfter(active.getLastEarningDate()));
            summary.setWithdrawableOrders(entry.getValue().stream()
                    .filter(order -> order.getEarningBalance().compareTo(BigDecimal.ZERO) > 0)
                    .map(this::toBalanceVo)
                    .toList());
            return summary;
        }).toList();
    }

    @Override
    public WorkConfigVo getWorkConfig() {
        WorkSchedule workSchedule = settingService.getWorkSchedule();
        WorkConfigVo result = new WorkConfigVo();
        result.setAllowedWeekdays(workSchedule.getAllowedWeekdays());
        result.setWorkAllowed(workSchedule.isWorkAllowed(clock.instant()));
        return result;
    }

    private ProductOrderVo purchaseInTransaction(ProductPurchaseDto dto) {
        CustomerBo customer = customerContextService.requireCurrentCustomer();
        // 与产品编辑、删除共享行锁，避免通过检查后产品经济参数或可售状态被并发改变。
        ProductBo product = productService.requireForUpdate(dto.getProductId());
        Preconditions.checkCondition(product.getStatus() == ProductStatus.ENABLED,
                i18nMessageService.get("system.market.product.disabled"));
        Instant now = clock.instant();
        Preconditions.checkCondition(baseMapper.selectActiveOrder(customer.getId(), product.getId(), now) == null,
                i18nMessageService.get("system.market.order.active.duplicate"));
        verifyPaymentPassword(customer.getId(), dto.getPaymentPassword());

        ProductOrderBo order = new ProductOrderBo();
        order.setOrderNo(UUID.randomUUID().toString().replace("-", ""));
        order.setCustomerId(customer.getId());
        order.setProductId(product.getId());
        order.setStartTime(now);
        WorkSchedule workSchedule = settingService.getWorkSchedule();
        order.setEndTime(workSchedule.resolveOrderEndTime(now, product.getPeriodDays()));
        order.setCompletedDays(0);
        order.setAmount(product.getAmount());
        order.setEarnedAmount(BigDecimal.ZERO);
        order.setEarningBalance(BigDecimal.ZERO);
        order.setLastEarning(BigDecimal.ZERO);
        // Market 关系由业务校验，不依赖外键隐式锁；以下订单、两类流水和资格随同一事务回滚。
        save(order);

        ProductLedgerBo productLedger = productLedger(
                order, product, ProductLedgerType.TRANSFER_IN, product.getAmount(), null);
        productLedgerService.save(productLedger);
        balanceMovements.apply(
                customer.getId(),
                LedgerType.PRODUCT_PURCHASE,
                product.getAmount(),
                productLedger.getId().toString());
        customerService.markEverPurchasedProduct(customer.getId());
        return toVo(order, productService.toVo(product), now);
    }

    private ProductOrderVo completeWorkInTransaction(Long orderId) {
        CustomerBo customer = customerContextService.requireCurrentCustomer();
        ProductOrderBo order = getById(orderId);
        Preconditions.checkCondition(order != null && order.getCustomerId().equals(customer.getId()),
                i18nMessageService.get("system.market.order.notFound"));
        Instant now = clock.instant();
        Preconditions.checkCondition(!now.isBefore(order.getStartTime()) && now.isBefore(order.getEndTime()),
                i18nMessageService.get("system.market.order.work.unavailable"));
        WorkSchedule workSchedule = settingService.getWorkSchedule();
        Preconditions.checkCondition(workSchedule.isWorkAllowed(now),
                i18nMessageService.get("system.market.order.work.unavailable"));
        LocalDate workDate = workSchedule.getWorkDate(now);
        // 日期必须严格递增：修改配置时区使“今天”回退时，也不能再次领取已结算日的收益。
        Preconditions.checkCondition(order.getLastEarningDate() == null
                        || workDate.isAfter(order.getLastEarningDate()),
                i18nMessageService.get("system.market.order.work.completed"));
        ProductBo product = productService.require(order.getProductId());
        CustomerBo latestCustomer = customerService.getCustomer(customer.getId());
        Preconditions.checkCondition(latestCustomer != null,
                i18nMessageService.get("system.customer.notFound"));
        BigDecimal dailyEarningRate = latestCustomer.getDailyEarningRateOverride() == null
                ? product.getDailyEarningRate()
                : latestCustomer.getDailyEarningRateOverride();
        // 0.01 最低金额只属于工作收益；支付入账另有正数原始金额舍入为零的契约。
        BigDecimal earning = order.getAmount()
                .multiply(dailyEarningRate)
                .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP)
                .max(MIN_AMOUNT);
        // 前面的读取用于业务反馈；跨请求防重由带日期条件的 UPDATE 和流水唯一约束共同保护。
        Preconditions.checkCondition(baseMapper.addEarning(order.getId(), workDate, earning) == 1,
                i18nMessageService.get("system.market.order.work.completed"));
        ProductLedgerBo ledger = productLedger(
                order, product, ProductLedgerType.EARNING, earning, workDate);
        productLedgerService.save(ledger);
        ProductOrderBo updated = getById(order.getId());
        return toVo(updated, productService.toVo(product), now);
    }

    private void transferOutInTransaction(ProductTransferOutDto dto) {
        CustomerBo customer = customerContextService.requireCurrentCustomer();
        ProductOrderBo order = getById(dto.getOrderId());
        Preconditions.checkCondition(order != null && order.getCustomerId().equals(customer.getId()),
                i18nMessageService.get("system.market.order.notFound"));
        verifyPaymentPassword(customer.getId(), dto.getPaymentPassword());
        // 扣减在数据库中比较余额，避免并发转出都依据同一份旧余额通过检查。
        Preconditions.checkCondition(baseMapper.decreaseEarningBalance(
                        order.getId(), customer.getId(), dto.getAmount()) == 1,
                i18nMessageService.get("system.market.order.earningBalance.insufficient"));
        ProductBo product = productService.require(order.getProductId());
        ProductLedgerBo productLedger = productLedger(
                order, product, ProductLedgerType.TRANSFER_OUT, dto.getAmount(), null);
        productLedgerService.save(productLedger);
        balanceMovements.apply(
                customer.getId(),
                LedgerType.PRODUCT_EARNING_TRANSFER,
                dto.getAmount(),
                productLedger.getId().toString());
    }

    private void verifyPaymentPassword(Long customerId, String paymentPassword) {
        PasswordVerifyResult result = paymentPasswordService.verifyPaymentPassword(customerId, paymentPassword);
        Preconditions.checkCondition(result != PasswordVerifyResult.LOCKED,
                i18nMessageService.get("system.customer.paymentPassword.locked"));
        Preconditions.checkArgument(result == PasswordVerifyResult.CORRECT,
                i18nMessageService.get("system.customer.paymentPassword.current.incorrect"));
    }

    private ProductLedgerBo productLedger(
            ProductOrderBo order,
            ProductBo product,
            ProductLedgerType type,
            BigDecimal amount,
            LocalDate workDate) {
        ProductLedgerBo ledger = new ProductLedgerBo();
        ledger.setOrderId(order.getId());
        ledger.setOrderNo(order.getOrderNo());
        ledger.setCustomerId(order.getCustomerId());
        ledger.setProductId(product.getId());
        ledger.setLevel(product.getLevel());
        ledger.setType(type);
        ledger.setAmount(amount);
        ledger.setWorkDate(workDate);
        return ledger;
    }

    private ProductOrderVo toVo(ProductOrderBo order, ProductVo product, Instant now) {
        ProductOrderVo result = new ProductOrderVo();
        result.setId(order.getId());
        result.setOrderNo(order.getOrderNo());
        result.setStartTime(order.getStartTime());
        result.setEndTime(order.getEndTime());
        result.setCompletedDays(order.getCompletedDays());
        result.setAmount(order.getAmount());
        result.setEarnedAmount(order.getEarnedAmount());
        result.setEarningBalance(order.getEarningBalance());
        result.setLastEarning(order.getLastEarning());
        result.setLastEarningDate(order.getLastEarningDate());
        result.setStatus(now.isBefore(order.getEndTime())
                ? ProductOrderStatus.IN_PROGRESS : ProductOrderStatus.EXPIRED);
        result.setProduct(product);
        result.setCreateTime(order.getCreateTime());
        return result;
    }

    private ProductLedgerVo toVo(ProductLedgerBo ledger, ProductVo product) {
        ProductLedgerVo result = new ProductLedgerVo();
        result.setId(ledger.getId());
        result.setOrderId(ledger.getOrderId());
        result.setOrderNo(ledger.getOrderNo());
        result.setLevel(ledger.getLevel());
        result.setType(ledger.getType());
        result.setAmount(ledger.getAmount());
        result.setWorkDate(ledger.getWorkDate());
        result.setCreateTime(ledger.getCreateTime());
        result.setProduct(product);
        return result;
    }

    private ProductOrderBalanceVo toBalanceVo(ProductOrderBo order) {
        ProductOrderBalanceVo result = new ProductOrderBalanceVo();
        result.setOrderId(order.getId());
        result.setOrderNo(order.getOrderNo());
        result.setEarningBalance(order.getEarningBalance());
        return result;
    }

    private boolean validTransferAmount(BigDecimal amount) {
        return amount != null
                && DecimalUtils.hasAtMostDecimalPlaces(amount)
                && amount.compareTo(MIN_AMOUNT) >= 0;
    }
}
