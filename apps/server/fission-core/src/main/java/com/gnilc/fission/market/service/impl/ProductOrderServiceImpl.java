package com.gnilc.fission.market.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.gnilc.common.base.Preconditions;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.customer.entity.VipPurchaseResult;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.entity.enums.PasswordVerifyResult;
import com.gnilc.fission.customer.service.CustomerContextService;
import com.gnilc.fission.customer.service.CustomerPaymentPasswordService;
import com.gnilc.fission.customer.service.VipLevelService;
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
import com.gnilc.fission.market.entity.vo.ProductPurchaseVo;
import com.gnilc.fission.market.entity.vo.ProductVo;
import com.gnilc.fission.market.entity.vo.ProductWorkResultVo;
import com.gnilc.fission.market.entity.vo.WorkConfigVo;
import com.gnilc.fission.market.service.ProductLedgerService;
import com.gnilc.fission.market.service.ProductOrderService;
import com.gnilc.fission.market.service.ProductService;
import com.gnilc.fission.setting.service.SettingService;
import com.gnilc.fission.setting.service.WorkSchedule;
import com.gnilc.fission.utils.DecimalRules;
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
import java.util.UUID;

@Service
public class ProductOrderServiceImpl extends ServiceImpl<ProductOrderDao, ProductOrderBo>
        implements ProductOrderService {
    private static final BigDecimal MIN_AMOUNT = new BigDecimal("0.01");

    private final ProductService productService;
    private final ProductLedgerService productLedgerService;
    private final CustomerContextService customerContextService;
    private final CustomerPaymentPasswordService paymentPasswordService;
    private final VipLevelService vipLevelService;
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
            VipLevelService vipLevelService,
            CustomerBalanceMovementService balanceMovements,
            SettingService settingService,
            TransactionTemplate transactionTemplate,
            I18nMessageService i18nMessageService,
            Clock clock) {
        this.productService = productService;
        this.productLedgerService = productLedgerService;
        this.customerContextService = customerContextService;
        this.paymentPasswordService = paymentPasswordService;
        this.vipLevelService = vipLevelService;
        this.balanceMovements = balanceMovements;
        this.settingService = settingService;
        this.transactionTemplate = transactionTemplate;
        this.i18nMessageService = i18nMessageService;
        this.clock = clock;
    }

    @Override
    public ProductPurchaseVo purchase(ProductPurchaseDto dto) {
        Preconditions.checkArgument(dto != null && dto.getProductId() != null && dto.getProductId() > 0,
                i18nMessageService.get("system.market.product.selection.required"));
        return transactionTemplate.execute(status -> purchaseInTransaction(dto));
    }

    @Override
    public ProductWorkResultVo completeWork(ProductCompleteWorkDto dto) {
        Preconditions.checkArgument(dto != null && dto.getProductId() != null && dto.getProductId() > 0,
                i18nMessageService.get("system.market.product.selection.required"));
        return transactionTemplate.execute(status -> completeWorkInTransaction(dto.getProductId()));
    }

    @Override
    public void transferOut(ProductTransferOutDto dto) {
        Preconditions.checkArgument(dto != null && dto.getOrderId() != null && dto.getOrderId() > 0,
                i18nMessageService.get("system.market.order.selection.required"));
        Preconditions.checkArgument(validTransferAmount(dto.getAmount()),
                i18nMessageService.get("system.market.order.transfer.amount.invalid"));
        dto.setAmount(dto.getAmount().setScale(2, RoundingMode.UNNECESSARY));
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
            List<ProductOrderBo> active = entry.getValue().stream()
                    .filter(order -> !now.isBefore(order.getStartTime()) && now.isBefore(order.getEndTime()))
                    .toList();
            summary.setActiveOrderCount(active.size());
            summary.setWorkCompletedToday(!active.isEmpty() && active.stream()
                    .noneMatch(order -> canEarnOn(order, today)));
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

    private ProductPurchaseVo purchaseInTransaction(ProductPurchaseDto dto) {
        // Serialize purchases before the first snapshot read, including across server instances.
        ProductBo product = productService.requireForUpdate(dto.getProductId());
        CustomerBo customer = customerContextService.requireCurrentCustomer();
        Preconditions.checkCondition(product.getStatus() == ProductStatus.ENABLED,
                i18nMessageService.get("system.market.product.disabled"));
        Instant now = clock.instant();
        long activeCount = baseMapper.countActiveOrders(customer.getId(), product.getId(), now);
        Preconditions.checkCondition(activeCount < product.getMaxActiveOrders(),
                i18nMessageService.get("system.market.order.limit.reached"));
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
        order.setEarnedAmount(BigDecimal.ZERO.setScale(2));
        order.setEarningBalance(BigDecimal.ZERO.setScale(2));
        order.setLastEarning(BigDecimal.ZERO.setScale(2));
        Preconditions.checkError(save(order), i18nMessageService.get("system.market.order.save.failed"));

        ProductLedgerBo productLedger = saveLedger(
                order, ProductLedgerType.TRANSFER_IN, order.getAmount(), null, BigDecimal.ZERO);
        VipPurchaseResult vip = vipLevelService.recordPurchase(customer.getId(), order.getAmount());
        balanceMovements.apply(
                customer.getId(),
                LedgerType.PRODUCT_PURCHASE,
                product.getAmount(),
                productLedger.getId().toString());
        ProductPurchaseVo result = new ProductPurchaseVo();
        fillOrder(result, order, productService.toVo(product), now);
        result.setEarnedExperience(order.getAmount());
        result.setPreviousVipLevel(vip.getPreviousVipLevel());
        result.setVipLevel(vip.getVipLevel());
        result.setVipExperience(vip.getVipExperience());
        return result;
    }

    private boolean canEarnOn(ProductOrderBo order, LocalDate workDate) {
        return order.getLastEarningDate() == null || workDate.isAfter(order.getLastEarningDate());
    }

    private ProductWorkResultVo completeWorkInTransaction(Long productId) {
        CustomerBo customer = customerContextService.requireCurrentCustomer();
        Instant now = clock.instant();
        WorkSchedule workSchedule = settingService.getWorkSchedule();
        Preconditions.checkCondition(workSchedule.isWorkAllowed(now),
                i18nMessageService.get("system.market.order.work.unavailable"));
        LocalDate workDate = workSchedule.getWorkDate(now);
        List<ProductOrderBo> active = baseMapper.selectActiveOrdersForUpdate(customer.getId(), productId, now);
        Preconditions.checkCondition(!active.isEmpty(),
                i18nMessageService.get("system.market.order.work.unavailable"));
        List<ProductOrderBo> pending = active.stream().filter(order -> canEarnOn(order, workDate)).toList();
        Preconditions.checkCondition(!pending.isEmpty(),
                i18nMessageService.get("system.market.order.work.completed"));
        BigDecimal baseEarningRate = customer.getDailyEarningRateOverride();
        if (baseEarningRate == null) {
            baseEarningRate = productService.require(productId).getDailyEarningRate();
        }
        BigDecimal vipBonusRate = vipLevelService.bonusRateFor(customer.getVipLevel());
        BigDecimal total = BigDecimal.ZERO;
        for (ProductOrderBo order : pending) {
            BigDecimal baseEarningAmount = earningAtRate(order.getAmount(), baseEarningRate).max(MIN_AMOUNT);
            BigDecimal vipBonusAmount = earningAtRate(order.getAmount(), vipBonusRate);
            BigDecimal earning = baseEarningAmount.add(vipBonusAmount);
            Preconditions.checkCondition(baseMapper.addEarning(order.getId(), workDate, earning) == 1,
                    i18nMessageService.get("system.market.order.work.completed"));
            saveLedger(order, ProductLedgerType.EARNING, earning, workDate, vipBonusAmount);
            total = total.add(earning);
        }
        ProductWorkResultVo result = new ProductWorkResultVo();
        result.setCompletedOrderCount(pending.size());
        result.setTotalEarnings(total);
        return result;
    }

    private BigDecimal earningAtRate(BigDecimal principal, BigDecimal rate) {
        return principal.multiply(rate).movePointLeft(2).setScale(2, RoundingMode.HALF_UP);
    }

    private void transferOutInTransaction(ProductTransferOutDto dto) {
        CustomerBo customer = customerContextService.requireCurrentCustomer();
        ProductOrderBo order = getById(dto.getOrderId());
        Preconditions.checkCondition(order != null && order.getCustomerId().equals(customer.getId()),
                i18nMessageService.get("system.market.order.notFound"));
        verifyPaymentPassword(customer.getId(), dto.getPaymentPassword());
        Preconditions.checkCondition(baseMapper.decreaseEarningBalance(
                        order.getId(), customer.getId(), dto.getAmount()) == 1,
                i18nMessageService.get("system.market.order.earningBalance.insufficient"));
        ProductLedgerBo productLedger = saveLedger(
                order, ProductLedgerType.TRANSFER_OUT, dto.getAmount(), null, BigDecimal.ZERO);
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

    private ProductLedgerBo saveLedger(
            ProductOrderBo order,
            ProductLedgerType type,
            BigDecimal amount,
            LocalDate workDate,
            BigDecimal vipBonusAmount) {
        ProductLedgerBo ledger = new ProductLedgerBo();
        ledger.setOrderId(order.getId());
        ledger.setOrderNo(order.getOrderNo());
        ledger.setCustomerId(order.getCustomerId());
        ledger.setProductId(order.getProductId());
        ledger.setType(type);
        ledger.setAmount(amount);
        ledger.setVipBonusAmount(vipBonusAmount);
        ledger.setWorkDate(workDate);
        Preconditions.checkError(productLedgerService.save(ledger),
                i18nMessageService.get("system.market.order.save.failed"));
        return ledger;
    }

    private ProductOrderVo toVo(ProductOrderBo order, ProductVo product, Instant now) {
        ProductOrderVo result = new ProductOrderVo();
        fillOrder(result, order, product, now);
        return result;
    }

    private void fillOrder(ProductOrderVo result, ProductOrderBo order, ProductVo product, Instant now) {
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
    }

    private ProductLedgerVo toVo(ProductLedgerBo ledger, ProductVo product) {
        ProductLedgerVo result = new ProductLedgerVo();
        result.setId(ledger.getId());
        result.setOrderId(ledger.getOrderId());
        result.setOrderNo(ledger.getOrderNo());
        result.setType(ledger.getType());
        result.setAmount(ledger.getAmount());
        result.setVipBonusAmount(ledger.getVipBonusAmount());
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
                && DecimalRules.hasAtMostTwoDecimalPlaces(amount)
                && amount.compareTo(MIN_AMOUNT) >= 0;
    }
}
