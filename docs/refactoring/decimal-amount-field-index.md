# BigDecimal 与金额完整字段索引

基线：1971d460，2026-09-11。业务范围、上下限、有效精度、舍入与特殊情况见 [盘点主表](decimal-amount-inventory.md)。本索引按真实声明定位，不为重复 BO/VO/DTO 重新制定规则。

## SQL：全部 27 个 DECIMAL 列

23,6 表示总23位、整数17位、小数6位；5,2表示总5位、整数3位、小数2位。下列为类型容量，业务下限与上限须叠加主表及所在建表语句的 CHECK。

| 表 | 列 | 类型 | 类型最小值 | 类型最大值 | 源码 |
| --- | --- | --- | --- | --- | --- |
| nv_product | amount | DECIMAL(23,6) | -99999999999999999.999999 | 99999999999999999.999999 | [DDL](../../apps/server/deploy/sql/19_market.sql#L39) |
| nv_product | daily_earning_rate | DECIMAL(5,2) | -999.99 | 999.99 | [DDL](../../apps/server/deploy/sql/19_market.sql#L40) |
| nv_customer_product_order | amount | DECIMAL(23,6) | -99999999999999999.999999 | 99999999999999999.999999 | [DDL](../../apps/server/deploy/sql/19_market.sql#L71) |
| nv_customer_product_order | earned_amount | DECIMAL(23,6) | -99999999999999999.999999 | 99999999999999999.999999 | [DDL](../../apps/server/deploy/sql/19_market.sql#L72) |
| nv_customer_product_order | earning_balance | DECIMAL(23,6) | -99999999999999999.999999 | 99999999999999999.999999 | [DDL](../../apps/server/deploy/sql/19_market.sql#L73) |
| nv_customer_product_order | last_earning | DECIMAL(23,6) | -99999999999999999.999999 | 99999999999999999.999999 | [DDL](../../apps/server/deploy/sql/19_market.sql#L74) |
| nv_customer_product_ledger | amount | DECIMAL(23,6) | -99999999999999999.999999 | 99999999999999999.999999 | [DDL](../../apps/server/deploy/sql/19_market.sql#L100) |
| nv_payment_channel | available_balance | DECIMAL(23,6) | -99999999999999999.999999 | 99999999999999999.999999 | [DDL](../../apps/server/deploy/sql/13_customer_deposit.sql#L43) |
| nv_deposit_amount_option | amount | DECIMAL(23,6) | -99999999999999999.999999 | 99999999999999999.999999 | [DDL](../../apps/server/deploy/sql/13_customer_deposit.sql#L86) |
| nv_deposit_amount_option | gift | DECIMAL(23,6) | -99999999999999999.999999 | 99999999999999999.999999 | [DDL](../../apps/server/deploy/sql/13_customer_deposit.sql#L87) |
| nv_deposit | principal | DECIMAL(23,6) | -99999999999999999.999999 | 99999999999999999.999999 | [DDL](../../apps/server/deploy/sql/13_customer_deposit.sql#L119) |
| nv_deposit | gift | DECIMAL(23,6) | -99999999999999999.999999 | 99999999999999999.999999 | [DDL](../../apps/server/deploy/sql/13_customer_deposit.sql#L120) |
| nv_deposit | paid_amount | DECIMAL(23,6) | -99999999999999999.999999 | 99999999999999999.999999 | [DDL](../../apps/server/deploy/sql/13_customer_deposit.sql#L121) |
| nv_payment_transaction | amount | DECIMAL(23,6) | -99999999999999999.999999 | 99999999999999999.999999 | [DDL](../../apps/server/deploy/sql/13_customer_deposit.sql#L145) |
| nv_payment_sub_transaction | amount | DECIMAL(23,6) | -99999999999999999.999999 | 99999999999999999.999999 | [DDL](../../apps/server/deploy/sql/13_customer_deposit.sql#L234) |
| nv_customer | balance | DECIMAL(23,6) | -99999999999999999.999999 | 99999999999999999.999999 | [DDL](../../apps/server/deploy/sql/08_customer.sql#L22) |
| nv_customer | daily_earning_rate_override | DECIMAL(5,2) | -999.99 | 999.99 | [DDL](../../apps/server/deploy/sql/08_customer.sql#L23) |
| nv_customer | deposit_total | DECIMAL(23,6) | -99999999999999999.999999 | 99999999999999999.999999 | [DDL](../../apps/server/deploy/sql/08_customer.sql#L25) |
| nv_customer | withdraw_total | DECIMAL(23,6) | -99999999999999999.999999 | 99999999999999999.999999 | [DDL](../../apps/server/deploy/sql/08_customer.sql#L26) |
| nv_customer_ledger | amount | DECIMAL(23,6) | -99999999999999999.999999 | 99999999999999999.999999 | [DDL](../../apps/server/deploy/sql/11_customer_finance.sql#L30) |
| nv_customer_ledger | balance_before | DECIMAL(23,6) | -99999999999999999.999999 | 99999999999999999.999999 | [DDL](../../apps/server/deploy/sql/11_customer_finance.sql#L34) |
| nv_customer_ledger | balance_after | DECIMAL(23,6) | -99999999999999999.999999 | 99999999999999999.999999 | [DDL](../../apps/server/deploy/sql/11_customer_finance.sql#L35) |
| nv_withdrawal_amount_option | amount | DECIMAL(23,6) | -99999999999999999.999999 | 99999999999999999.999999 | [DDL](../../apps/server/deploy/sql/15_customer_withdrawal.sql#L62) |
| nv_withdrawal | amount | DECIMAL(23,6) | -99999999999999999.999999 | 99999999999999999.999999 | [DDL](../../apps/server/deploy/sql/15_customer_withdrawal.sql#L80) |
| nv_withdrawal | fee | DECIMAL(23,6) | -99999999999999999.999999 | 99999999999999999.999999 | [DDL](../../apps/server/deploy/sql/15_customer_withdrawal.sql#L81) |
| nv_withdrawal | net_amount | DECIMAL(23,6) | -99999999999999999.999999 | 99999999999999999.999999 | [DDL](../../apps/server/deploy/sql/15_customer_withdrawal.sql#L82) |
| nv_referral_tier | rate | DECIMAL(5,2) | -999.99 | 999.99 | [DDL](../../apps/server/deploy/sql/14_customer_referral.sql#L28) |

## Java：BigDecimal 字段和常量声明

包含 BO、VO、DTO、内部协作类型及数值常量；BigDecimal 不是这些字段的统一业务范围。常量行用于定位重复边界。返回值/局部中间计算不算独立字段；对应规则在主表按业务列出。

| 类型 / 所属文件 | 声明 | 位置 |
| --- | --- | --- |
| DepositAmountRules | `private static final BigDecimal MAX_AMOUNT =` | 源码（基线实现，现已删除） |
| WithdrawalAmountRules | `private static final BigDecimal MAX_AMOUNT = new BigDecimal("99999999999999999");` | 源码（基线实现，现已删除） |
| WithdrawalAmountRules | `private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");` | 源码（基线实现，现已删除） |
| SettingKeys | `private static final BigDecimal MAX_AMOUNT = new BigDecimal("99999999999999999.99");` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/setting/SettingKeys.java#L37) |
| CustomerServiceImpl | `private static final BigDecimal MIN_DAILY_EARNING_RATE = new BigDecimal("0.01");` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/customer/service/impl/CustomerServiceImpl.java#L82) |
| CustomerServiceImpl | `private static final BigDecimal MAX_DAILY_EARNING_RATE = new BigDecimal("100.00");` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/customer/service/impl/CustomerServiceImpl.java#L83) |
| CustomerBalanceAdjustmentDto | `private BigDecimal amount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/customer/entity/dto/CustomerBalanceAdjustmentDto.java#L14) |
| TeamCustomerVo | `private BigDecimal depositTotal;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/customer/entity/vo/TeamCustomerVo.java#L40) |
| TeamCustomerVo | `private BigDecimal withdrawTotal;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/customer/entity/vo/TeamCustomerVo.java#L44) |
| CustomerInfoVo | `private BigDecimal balance;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/customer/entity/vo/CustomerInfoVo.java#L48) |
| CustomerInfoVo | `private BigDecimal depositTotal;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/customer/entity/vo/CustomerInfoVo.java#L52) |
| CustomerInfoVo | `private BigDecimal withdrawTotal;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/customer/entity/vo/CustomerInfoVo.java#L56) |
| CustomerTeamVo | `private BigDecimal depositTotal;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/customer/entity/vo/CustomerTeamVo.java#L39) |
| CustomerTeamVo | `private BigDecimal withdrawTotal;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/customer/entity/vo/CustomerTeamVo.java#L43) |
| TeamOverviewVo | `private BigDecimal level1TotalEarned;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/customer/entity/vo/TeamOverviewVo.java#L49) |
| TeamOverviewVo | `private BigDecimal level2TotalEarned;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/customer/entity/vo/TeamOverviewVo.java#L53) |
| TeamOverviewVo | `private BigDecimal level3TotalEarned;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/customer/entity/vo/TeamOverviewVo.java#L57) |
| TeamOverviewVo | `private BigDecimal currentTierRate;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/customer/entity/vo/TeamOverviewVo.java#L70) |
| CustomerSummaryVo | `private BigDecimal balance;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/customer/entity/vo/CustomerSummaryVo.java#L53) |
| CustomerSummaryVo | `private BigDecimal depositTotal;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/customer/entity/vo/CustomerSummaryVo.java#L57) |
| CustomerSummaryVo | `private BigDecimal withdrawTotal;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/customer/entity/vo/CustomerSummaryVo.java#L61) |
| CustomerDetailVo | `private BigDecimal balance;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/customer/entity/vo/CustomerDetailVo.java#L55) |
| CustomerDetailVo | `private BigDecimal dailyEarningRateOverride;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/customer/entity/vo/CustomerDetailVo.java#L60) |
| CustomerDetailVo | `private BigDecimal depositTotal;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/customer/entity/vo/CustomerDetailVo.java#L64) |
| CustomerDetailVo | `private BigDecimal withdrawTotal;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/customer/entity/vo/CustomerDetailVo.java#L68) |
| CustomerBo | `private BigDecimal balance;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/customer/entity/bo/CustomerBo.java#L79) |
| CustomerBo | `private BigDecimal dailyEarningRateOverride;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/customer/entity/bo/CustomerBo.java#L83) |
| CustomerBo | `private BigDecimal depositTotal;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/customer/entity/bo/CustomerBo.java#L86) |
| CustomerBo | `private BigDecimal withdrawTotal;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/customer/entity/bo/CustomerBo.java#L89) |
| ReferralLevelRates | `BigDecimal level1;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/setting/service/ReferralLevelRates.java#L11) |
| ReferralLevelRates | `BigDecimal level2;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/setting/service/ReferralLevelRates.java#L12) |
| ReferralLevelRates | `BigDecimal level3;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/setting/service/ReferralLevelRates.java#L13) |
| WithdrawalSettings | `BigDecimal feeRate;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/setting/service/WithdrawalSettings.java#L10) |
| WithdrawalSettings | `BigDecimal minAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/setting/service/WithdrawalSettings.java#L11) |
| WithdrawalSettings | `BigDecimal maxAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/setting/service/WithdrawalSettings.java#L12) |
| RegSettingVo | `private BigDecimal regGiftAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/setting/entity/vo/RegSettingVo.java#L14) |
| WithdrawalSettingVo | `private BigDecimal minAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/setting/entity/vo/WithdrawalSettingVo.java#L15) |
| WithdrawalSettingVo | `private BigDecimal maxAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/setting/entity/vo/WithdrawalSettingVo.java#L17) |
| ProductOrderServiceImpl | `private static final BigDecimal MIN_AMOUNT = new BigDecimal("0.01");` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/market/service/impl/ProductOrderServiceImpl.java#L61) |
| ProductServiceImpl | `private static final BigDecimal MIN_AMOUNT = new BigDecimal("0.01");` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/market/service/impl/ProductServiceImpl.java#L38) |
| ProductServiceImpl | `private static final BigDecimal MAX_AMOUNT = new BigDecimal("9999999999.99");` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/market/service/impl/ProductServiceImpl.java#L39) |
| ProductServiceImpl | `private static final BigDecimal MAX_RATE = new BigDecimal("100.00");` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/market/service/impl/ProductServiceImpl.java#L40) |
| ProductDto | `private BigDecimal amount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/market/entity/dto/ProductDto.java#L15) |
| ProductDto | `private BigDecimal dailyEarningRate;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/market/entity/dto/ProductDto.java#L16) |
| ProductTransferOutDto | `private BigDecimal amount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/market/entity/dto/ProductTransferOutDto.java#L10) |
| ProductCustomerSummaryVo | `private BigDecimal earningBalance;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/market/entity/vo/ProductCustomerSummaryVo.java#L13) |
| ProductCustomerSummaryVo | `private BigDecimal yesterdayEarnings;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/market/entity/vo/ProductCustomerSummaryVo.java#L15) |
| ProductCustomerSummaryVo | `private BigDecimal earnedAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/market/entity/vo/ProductCustomerSummaryVo.java#L17) |
| ProductLedgerVo | `private BigDecimal amount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/market/entity/vo/ProductLedgerVo.java#L19) |
| ProductOrderBalanceVo | `private BigDecimal earningBalance;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/market/entity/vo/ProductOrderBalanceVo.java#L13) |
| ProductOrderVo | `private BigDecimal amount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/market/entity/vo/ProductOrderVo.java#L19) |
| ProductOrderVo | `private BigDecimal earnedAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/market/entity/vo/ProductOrderVo.java#L21) |
| ProductOrderVo | `private BigDecimal earningBalance;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/market/entity/vo/ProductOrderVo.java#L23) |
| ProductOrderVo | `private BigDecimal lastEarning;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/market/entity/vo/ProductOrderVo.java#L25) |
| ProductVo | `private BigDecimal amount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/market/entity/vo/ProductVo.java#L25) |
| ProductVo | `private BigDecimal dailyEarningRate;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/market/entity/vo/ProductVo.java#L27) |
| ProductOrderBo | `private BigDecimal amount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/market/entity/bo/ProductOrderBo.java#L35) |
| ProductOrderBo | `private BigDecimal earnedAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/market/entity/bo/ProductOrderBo.java#L36) |
| ProductOrderBo | `private BigDecimal earningBalance;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/market/entity/bo/ProductOrderBo.java#L37) |
| ProductOrderBo | `private BigDecimal lastEarning;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/market/entity/bo/ProductOrderBo.java#L38) |
| ProductBo | `private BigDecimal amount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/market/entity/bo/ProductBo.java#L34) |
| ProductBo | `private BigDecimal dailyEarningRate;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/market/entity/bo/ProductBo.java#L35) |
| ProductLedgerBo | `private BigDecimal amount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/market/entity/bo/ProductLedgerBo.java#L36) |
| CustomerLedgerQueryDto | `private BigDecimal amountMin;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/finance/entity/dto/CustomerLedgerQueryDto.java#L21) |
| CustomerLedgerQueryDto | `private BigDecimal amountMax;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/finance/entity/dto/CustomerLedgerQueryDto.java#L22) |
| CustomerLedgerSummaryVo | `private BigDecimal amount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/finance/entity/vo/CustomerLedgerSummaryVo.java#L17) |
| CustomerLedgerSummaryVo | `private BigDecimal balanceBefore;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/finance/entity/vo/CustomerLedgerSummaryVo.java#L19) |
| CustomerLedgerSummaryVo | `private BigDecimal balanceAfter;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/finance/entity/vo/CustomerLedgerSummaryVo.java#L21) |
| CustomerLedgerVo | `private BigDecimal amount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/finance/entity/vo/CustomerLedgerVo.java#L22) |
| CustomerLedgerVo | `private BigDecimal balanceBefore;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/finance/entity/vo/CustomerLedgerVo.java#L25) |
| CustomerLedgerVo | `private BigDecimal balanceAfter;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/finance/entity/vo/CustomerLedgerVo.java#L27) |
| CustomerLedgerBo | `private BigDecimal amount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/finance/entity/bo/CustomerLedgerBo.java#L36) |
| CustomerLedgerBo | `private BigDecimal balanceBefore;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/finance/entity/bo/CustomerLedgerBo.java#L48) |
| CustomerLedgerBo | `private BigDecimal balanceAfter;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/finance/entity/bo/CustomerLedgerBo.java#L51) |
| WithdrawalQueryDto | `private BigDecimal amountMin;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/withdrawal/entity/dto/WithdrawalQueryDto.java#L19) |
| WithdrawalQueryDto | `private BigDecimal amountMax;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/withdrawal/entity/dto/WithdrawalQueryDto.java#L20) |
| WithdrawalSummaryVo | `private BigDecimal amount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/withdrawal/entity/vo/WithdrawalSummaryVo.java#L19) |
| WithdrawalSummaryVo | `private BigDecimal fee;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/withdrawal/entity/vo/WithdrawalSummaryVo.java#L21) |
| WithdrawalSummaryVo | `private BigDecimal netAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/withdrawal/entity/vo/WithdrawalSummaryVo.java#L23) |
| WithdrawalConfigVo | `private BigDecimal minAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/withdrawal/entity/vo/WithdrawalConfigVo.java#L18) |
| WithdrawalConfigVo | `private BigDecimal maxAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/withdrawal/entity/vo/WithdrawalConfigVo.java#L20) |
| TransferAttemptVo | `private BigDecimal amount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/withdrawal/entity/vo/TransferAttemptVo.java#L24) |
| WithdrawalVo | `private BigDecimal amount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/withdrawal/entity/vo/WithdrawalVo.java#L29) |
| WithdrawalVo | `private BigDecimal fee;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/withdrawal/entity/vo/WithdrawalVo.java#L31) |
| WithdrawalVo | `private BigDecimal netAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/withdrawal/entity/vo/WithdrawalVo.java#L33) |
| WithdrawalAmountOptionVo | `private BigDecimal amount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/withdrawal/entity/vo/WithdrawalAmountOptionVo.java#L16) |
| WithdrawalAmountOptionBo | `private BigDecimal amount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/withdrawal/entity/bo/WithdrawalAmountOptionBo.java#L28) |
| WithdrawalBo | `private BigDecimal amount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/withdrawal/entity/bo/WithdrawalBo.java#L38) |
| WithdrawalBo | `private BigDecimal fee;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/withdrawal/entity/bo/WithdrawalBo.java#L39) |
| WithdrawalBo | `private BigDecimal netAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/withdrawal/entity/bo/WithdrawalBo.java#L40) |
| VerifiedPaymentSubTransaction | `BigDecimal amount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/payment/service/VerifiedPaymentSubTransaction.java#L20) |
| CollectionOrderQueryRequest | `BigDecimal amount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/payment/strategy/collection/CollectionOrderQueryRequest.java#L14) |
| CollectionInitiationRequest | `BigDecimal amount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/payment/strategy/collection/CollectionInitiationRequest.java#L14) |
| CollectionCallbackContext | `BigDecimal amount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/payment/strategy/collection/CollectionCallbackContext.java#L13) |
| CollectionOrderQueryResult | `BigDecimal originalAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/payment/strategy/collection/CollectionOrderQueryResult.java#L12) |
| CollectionOrderQueryResult | `BigDecimal paidAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/payment/strategy/collection/CollectionOrderQueryResult.java#L13) |
| TransferInitiationRequest | `BigDecimal amount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/payment/strategy/transfer/TransferInitiationRequest.java#L14) |
| TransferOrderQueryRequest | `BigDecimal amount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/payment/strategy/transfer/TransferOrderQueryRequest.java#L14) |
| TransferOrderQueryResult | `BigDecimal transferAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/payment/strategy/transfer/TransferOrderQueryResult.java#L12) |
| TransferCallbackContext | `BigDecimal amount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/payment/strategy/transfer/TransferCallbackContext.java#L13) |
| MchBalanceQueryResult | `BigDecimal totalAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/payment/strategy/query/MchBalanceQueryResult.java#L15) |
| MchBalanceQueryResult | `BigDecimal frozenAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/payment/strategy/query/MchBalanceQueryResult.java#L16) |
| MchBalanceQueryResult | `BigDecimal availableAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/payment/strategy/query/MchBalanceQueryResult.java#L17) |
| ProviderCallbackLogVo | `private BigDecimal amount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/payment/entity/vo/ProviderCallbackLogVo.java#L20) |
| PaymentTransactionVo | `private BigDecimal amount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/payment/entity/vo/PaymentTransactionVo.java#L21) |
| TransferOrderQueryVo | `BigDecimal transferAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/payment/entity/vo/TransferOrderQueryVo.java#L15) |
| PaymentChannelVo | `private BigDecimal availableBalance;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/payment/entity/vo/PaymentChannelVo.java#L25) |
| MchBalanceQueryVo | `BigDecimal totalAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/payment/entity/vo/MchBalanceQueryVo.java#L13) |
| MchBalanceQueryVo | `BigDecimal frozenAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/payment/entity/vo/MchBalanceQueryVo.java#L15) |
| MchBalanceQueryVo | `BigDecimal availableAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/payment/entity/vo/MchBalanceQueryVo.java#L17) |
| CollectionOrderQueryVo | `BigDecimal originalAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/payment/entity/vo/CollectionOrderQueryVo.java#L15) |
| CollectionOrderQueryVo | `BigDecimal paidAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/payment/entity/vo/CollectionOrderQueryVo.java#L17) |
| PaymentSubTransactionBo | `private BigDecimal amount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/payment/entity/bo/PaymentSubTransactionBo.java#L34) |
| PaymentChannelBo | `private BigDecimal availableBalance;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/payment/entity/bo/PaymentChannelBo.java#L73) |
| PaymentTransactionBo | `private BigDecimal amount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/payment/entity/bo/PaymentTransactionBo.java#L42) |
| DepositQueryDto | `private BigDecimal principalMin;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/deposit/entity/dto/DepositQueryDto.java#L22) |
| DepositQueryDto | `private BigDecimal principalMax;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/deposit/entity/dto/DepositQueryDto.java#L23) |
| DepositSummaryVo | `private BigDecimal principal;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/deposit/entity/vo/DepositSummaryVo.java#L16) |
| DepositSummaryVo | `private BigDecimal gift;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/deposit/entity/vo/DepositSummaryVo.java#L18) |
| DepositSummaryVo | `private BigDecimal paidAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/deposit/entity/vo/DepositSummaryVo.java#L20) |
| DepositSummaryVo | `private BigDecimal credit;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/deposit/entity/vo/DepositSummaryVo.java#L22) |
| DepositVo | `private BigDecimal principal;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/deposit/entity/vo/DepositVo.java#L27) |
| DepositVo | `private BigDecimal gift;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/deposit/entity/vo/DepositVo.java#L29) |
| DepositVo | `private BigDecimal paidAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/deposit/entity/vo/DepositVo.java#L31) |
| DepositVo | `private BigDecimal credit;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/deposit/entity/vo/DepositVo.java#L33) |
| DepositAmountOptionVo | `private BigDecimal amount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/deposit/entity/vo/DepositAmountOptionVo.java#L16) |
| DepositAmountOptionVo | `private BigDecimal gift;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/deposit/entity/vo/DepositAmountOptionVo.java#L18) |
| DepositAmountOptionBo | `private BigDecimal amount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/deposit/entity/bo/DepositAmountOptionBo.java#L31) |
| DepositAmountOptionBo | `private BigDecimal gift;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/deposit/entity/bo/DepositAmountOptionBo.java#L33) |
| DepositBo | `private BigDecimal principal;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/deposit/entity/bo/DepositBo.java#L33) |
| DepositBo | `private BigDecimal gift;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/deposit/entity/bo/DepositBo.java#L34) |
| DepositBo | `private BigDecimal paidAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/deposit/entity/bo/DepositBo.java#L35) |
| ReferralRewardService | `private static final BigDecimal ONE_HUNDRED = new BigDecimal("100.00");` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/referral/service/ReferralRewardService.java#L22) |
| ReferralTierItemDto | `private BigDecimal rate;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/referral/entity/dto/ReferralTierItemDto.java#L12) |
| ReferralTierVo | `private BigDecimal rate;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/referral/entity/vo/ReferralTierVo.java#L15) |
| ReferralTierBo | `private BigDecimal rate;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/referral/entity/bo/ReferralTierBo.java#L33) |
| StatisticsRangeSummaryVo | `private BigDecimal depositAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/statistics/model/StatisticsRangeSummaryVo.java#L15) |
| StatisticsRangeSummaryVo | `private BigDecimal withdrawalAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/statistics/model/StatisticsRangeSummaryVo.java#L17) |
| StatisticsOverviewVo | `private BigDecimal todayDepositAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/statistics/model/StatisticsOverviewVo.java#L21) |
| StatisticsOverviewVo | `private BigDecimal totalDepositAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/statistics/model/StatisticsOverviewVo.java#L23) |
| StatisticsOverviewVo | `private BigDecimal todayWithdrawalAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/statistics/model/StatisticsOverviewVo.java#L25) |
| StatisticsOverviewVo | `private BigDecimal totalWithdrawalAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/statistics/model/StatisticsOverviewVo.java#L27) |
| StatisticsOverviewVo | `private BigDecimal todayWorkEarningAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/statistics/model/StatisticsOverviewVo.java#L31) |
| StatisticsOverviewVo | `private BigDecimal totalWorkEarningAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/statistics/model/StatisticsOverviewVo.java#L33) |
| StatisticsTrendPointVo | `private BigDecimal depositAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/statistics/model/StatisticsTrendPointVo.java#L19) |
| StatisticsTrendPointVo | `private BigDecimal withdrawalAmount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/statistics/model/StatisticsTrendPointVo.java#L21) |

## Java：集合元素、嵌套字段与泛型 Setting 声明

这些声明补足普通标量扫描；SettingKey 的类型参数代表解析后的 BigDecimal，不代表数据库直接存 DECIMAL。

另外五个泛型规则定义都位于 [SettingKeys](../../apps/server/fission-core/src/main/java/com/gnilc/fission/setting/SettingKeys.java)：REG_GIFT_AMOUNT、REFERRAL_LEVEL_REWARD_L1_RATE、REFERRAL_LEVEL_REWARD_L2_RATE、REFERRAL_LEVEL_REWARD_L3_RATE、WITHDRAWAL_FEE_RATE。其上下限见主表，连同下表中的提现上下限，共七个BigDecimal Setting定义。

| 类型 | 声明 | 位置 |
| --- | --- | --- |
| SettingKeys.java | `public static final SettingKey<BigDecimal> WITHDRAWAL_MIN_AMOUNT =` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/setting/SettingKeys.java#L75) |
| SettingKeys.java | `public static final SettingKey<BigDecimal> WITHDRAWAL_MAX_AMOUNT =` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/setting/SettingKeys.java#L77) |
| WithdrawalConfigVo.java | `private List<BigDecimal> amounts;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/withdrawal/entity/vo/WithdrawalConfigVo.java#L27) |
| DepositCatalogVo.java | `private BigDecimal amount;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/deposit/entity/vo/DepositCatalogVo.java#L17) |
| DepositCatalogVo.java | `private BigDecimal gift;` | [源码](../../apps/server/fission-core/src/main/java/com/gnilc/fission/deposit/entity/vo/DepositCatalogVo.java#L19) |

## 前端 API：金额 / 比例相关字段声明索引

覆盖两个应用 API 目录下 amount、balance、rate、earning、principal、gift、total、fee 名称。包含 total 计数、分页和其他误匹配项；这些不是金额，主表不把它们应用金额精度。此表是完整声明排查索引，不等于每行都存在问题；页面编辑和计算约束另见主表。

| API 文件 | 声明 | 位置 |
| --- | --- | --- |
| admin / types.ts | `totalCount: number;` | [源码](../../apps/admin/src/api/types.ts#L10) |
| admin / types.ts | `totalPage: number;` | [源码](../../apps/admin/src/api/types.ts#L11) |
| admin / system/statistics.ts | `todayDepositAmount: Amount;` | [源码](../../apps/admin/src/api/system/statistics.ts#L17) |
| admin / system/statistics.ts | `todayWithdrawalAmount: Amount;` | [源码](../../apps/admin/src/api/system/statistics.ts#L23) |
| admin / system/statistics.ts | `todayWorkEarningAmount: Amount;` | [源码](../../apps/admin/src/api/system/statistics.ts#L24) |
| admin / system/statistics.ts | `totalCustomerCount: string;` | [源码](../../apps/admin/src/api/system/statistics.ts#L25) |
| admin / system/statistics.ts | `totalDepositAmount: Amount;` | [源码](../../apps/admin/src/api/system/statistics.ts#L26) |
| admin / system/statistics.ts | `totalDepositCustomerCount: string;` | [源码](../../apps/admin/src/api/system/statistics.ts#L27) |
| admin / system/statistics.ts | `totalInvitedEverDepositedCustomerCount: string;` | [源码](../../apps/admin/src/api/system/statistics.ts#L28) |
| admin / system/statistics.ts | `totalInvitedRegistrationCustomerCount: string;` | [源码](../../apps/admin/src/api/system/statistics.ts#L29) |
| admin / system/statistics.ts | `totalWithdrawalAmount: Amount;` | [源码](../../apps/admin/src/api/system/statistics.ts#L30) |
| admin / system/statistics.ts | `totalWorkEarningAmount: Amount;` | [源码](../../apps/admin/src/api/system/statistics.ts#L31) |
| admin / system/statistics.ts | `depositAmount: Amount;` | [源码](../../apps/admin/src/api/system/statistics.ts#L41) |
| admin / system/statistics.ts | `withdrawalAmount: Amount;` | [源码](../../apps/admin/src/api/system/statistics.ts#L45) |
| admin / system/customer.ts | `amount: string;` | [源码](../../apps/admin/src/api/system/customer.ts#L16) |
| admin / system/customer.ts | `balance: string;` | [源码](../../apps/admin/src/api/system/customer.ts#L28) |
| admin / system/customer.ts | `depositTotal: string;` | [源码](../../apps/admin/src/api/system/customer.ts#L31) |
| admin / system/customer.ts | `withdrawTotal: string;` | [源码](../../apps/admin/src/api/system/customer.ts#L49) |
| admin / system/customer.ts | `dailyEarningRateOverride: null \| string;` | [源码](../../apps/admin/src/api/system/customer.ts#L53) |
| admin / system/customer.ts | `depositTotal: string;` | [源码](../../apps/admin/src/api/system/customer.ts#L76) |
| admin / system/customer.ts | `withdrawTotal: string;` | [源码](../../apps/admin/src/api/system/customer.ts#L85) |
| admin / system/customer.ts | `dailyEarningRateOverride: null \| string,` | [源码](../../apps/admin/src/api/system/customer.ts#L179) |
| admin / system/setting.ts | `level1Rate: string;` | [源码](../../apps/admin/src/api/system/setting.ts#L23) |
| admin / system/setting.ts | `level2Rate: string;` | [源码](../../apps/admin/src/api/system/setting.ts#L24) |
| admin / system/setting.ts | `level3Rate: string;` | [源码](../../apps/admin/src/api/system/setting.ts#L25) |
| admin / system/setting.ts | `regGiftAmount: string;` | [源码](../../apps/admin/src/api/system/setting.ts#L30) |
| admin / system/setting.ts | `feeRate: string;` | [源码](../../apps/admin/src/api/system/setting.ts#L57) |
| admin / system/setting.ts | `maxAmount: string;` | [源码](../../apps/admin/src/api/system/setting.ts#L58) |
| admin / system/setting.ts | `minAmount: string;` | [源码](../../apps/admin/src/api/system/setting.ts#L59) |
| admin / system/setting.ts | `rate: number;` | [源码](../../apps/admin/src/api/system/setting.ts#L83) |
| admin / system/market.ts | `amount: string;` | [源码](../../apps/admin/src/api/system/market.ts#L18) |
| admin / system/market.ts | `dailyEarningRate: string;` | [源码](../../apps/admin/src/api/system/market.ts#L23) |
| admin / system/market.ts | `amount: number;` | [源码](../../apps/admin/src/api/system/market.ts#L61) |
| admin / system/market.ts | `dailyEarningRate: number;` | [源码](../../apps/admin/src/api/system/market.ts#L62) |
| admin / system/finance.ts | `availableBalance: null \| string;` | [源码](../../apps/admin/src/api/system/finance.ts#L77) |
| admin / system/finance.ts | `mchBalanceQueryEndpoint: null \| string;` | [源码](../../apps/admin/src/api/system/finance.ts#L90) |
| admin / system/finance.ts | `mchBalanceQuerySecret?: string;` | [源码](../../apps/admin/src/api/system/finance.ts#L100) |
| admin / system/finance.ts | `amount: string;` | [源码](../../apps/admin/src/api/system/finance.ts#L107) |
| admin / system/finance.ts | `gift: string;` | [源码](../../apps/admin/src/api/system/finance.ts#L109) |
| admin / system/finance.ts | `gift: string;` | [源码](../../apps/admin/src/api/system/finance.ts#L126) |
| admin / system/finance.ts | `paidAmount: string;` | [源码](../../apps/admin/src/api/system/finance.ts#L131) |
| admin / system/finance.ts | `principal: string;` | [源码](../../apps/admin/src/api/system/finance.ts#L133) |
| admin / system/finance.ts | `principalMax?: string;` | [源码](../../apps/admin/src/api/system/finance.ts#L161) |
| admin / system/finance.ts | `principalMin?: string;` | [源码](../../apps/admin/src/api/system/finance.ts#L162) |
| admin / system/finance.ts | `amount?: string;` | [源码](../../apps/admin/src/api/system/finance.ts#L169) |
| admin / system/finance.ts | `amount: string;` | [源码](../../apps/admin/src/api/system/finance.ts#L220) |
| admin / system/finance.ts | `amount: string;` | [源码](../../apps/admin/src/api/system/finance.ts#L233) |
| admin / system/finance.ts | `fee: string;` | [源码](../../apps/admin/src/api/system/finance.ts#L239) |
| admin / system/finance.ts | `netAmount: string;` | [源码](../../apps/admin/src/api/system/finance.ts#L241) |
| admin / system/finance.ts | `amount: string;` | [源码](../../apps/admin/src/api/system/finance.ts#L260) |
| admin / system/finance.ts | `amount: string;` | [源码](../../apps/admin/src/api/system/finance.ts#L294) |
| admin / system/finance.ts | `originalAmount: string;` | [源码](../../apps/admin/src/api/system/finance.ts#L327) |
| admin / system/finance.ts | `paidAmount: string;` | [源码](../../apps/admin/src/api/system/finance.ts#L328) |
| admin / system/finance.ts | `transferAmount: string;` | [源码](../../apps/admin/src/api/system/finance.ts#L338) |
| admin / system/finance.ts | `availableAmount: string;` | [源码](../../apps/admin/src/api/system/finance.ts#L342) |
| admin / system/finance.ts | `frozenAmount: null \| string;` | [源码](../../apps/admin/src/api/system/finance.ts#L343) |
| admin / system/finance.ts | `totalAmount: null \| string;` | [源码](../../apps/admin/src/api/system/finance.ts#L345) |
| admin / system/finance.ts | `amountMax?: string;` | [源码](../../apps/admin/src/api/system/finance.ts#L349) |
| admin / system/finance.ts | `amountMin?: string;` | [源码](../../apps/admin/src/api/system/finance.ts#L350) |
| admin / system/finance.ts | `amount: string;` | [源码](../../apps/admin/src/api/system/finance.ts#L364) |
| admin / system/finance.ts | `balanceAfter: string;` | [源码](../../apps/admin/src/api/system/finance.ts#L365) |
| admin / system/finance.ts | `balanceBefore: string;` | [源码](../../apps/admin/src/api/system/finance.ts#L366) |
| admin / system/finance.ts | `amountMax?: string;` | [源码](../../apps/admin/src/api/system/finance.ts#L380) |
| admin / system/finance.ts | `amountMin?: string;` | [源码](../../apps/admin/src/api/system/finance.ts#L381) |
| admin / system/finance.ts | `amount: string,` | [源码](../../apps/admin/src/api/system/finance.ts#L467) |
| admin / system/finance.ts | `export function createWithdrawalAmountOption(amount: string) {` | [源码](../../apps/admin/src/api/system/finance.ts#L538) |
| admin / system/finance.ts | `export function updateWithdrawalAmountOption(id: string, amount: string) {` | [源码](../../apps/admin/src/api/system/finance.ts#L544) |
| admin / system/**tests**/finance-contracts.test.ts | `{ amount: '100.123456', reason: 'Confirmed by provider' },` | [源码](../../apps/admin/src/api/system/__tests__/finance-contracts.test.ts#L67) |
| admin / system/**tests**/finance-contracts.test.ts | `mchBalanceQueryEndpoint: 'https://provider.test/query/balance',` | [源码](../../apps/admin/src/api/system/__tests__/finance-contracts.test.ts#L132) |
| admin / system/**tests**/finance-contracts.test.ts | `mchBalanceQuerySecret: 'balance-query-secret',` | [源码](../../apps/admin/src/api/system/__tests__/finance-contracts.test.ts#L133) |
| admin / system/**tests**/finance-contracts.test.ts | `mchBalanceQueryEndpoint: null,` | [源码](../../apps/admin/src/api/system/__tests__/finance-contracts.test.ts#L148) |
| admin / system/**tests**/customer-setting-contracts.test.ts | `regGiftAmount: '25.50',` | [源码](../../apps/admin/src/api/system/__tests__/customer-setting-contracts.test.ts#L40) |
| admin / system/**tests**/customer-setting-contracts.test.ts | `await addCustomerBalance({ amount: '25.50', customerId: '7' });` | [源码](../../apps/admin/src/api/system/__tests__/customer-setting-contracts.test.ts#L108) |
| admin / system/**tests**/customer-setting-contracts.test.ts | `await deductCustomerBalance({ amount: '5.25', customerId: '7' });` | [源码](../../apps/admin/src/api/system/__tests__/customer-setting-contracts.test.ts#L109) |
| admin / system/**tests**/customer-setting-contracts.test.ts | `['/customer/balance/add', { amount: '25.50', customerId: '7' }],` | [源码](../../apps/admin/src/api/system/__tests__/customer-setting-contracts.test.ts#L149) |
| admin / system/**tests**/customer-setting-contracts.test.ts | `['/customer/balance/deduct', { amount: '5.25', customerId: '7' }],` | [源码](../../apps/admin/src/api/system/__tests__/customer-setting-contracts.test.ts#L150) |
| admin / system/**tests**/customer-setting-contracts.test.ts | `{ customerId: '7', dailyEarningRateOverride: '8.25' },` | [源码](../../apps/admin/src/api/system/__tests__/customer-setting-contracts.test.ts#L153) |
| admin / system/**tests**/market-contracts.test.ts | `amount: 100,` | [源码](../../apps/admin/src/api/system/__tests__/market-contracts.test.ts#L24) |
| admin / system/**tests**/market-contracts.test.ts | `dailyEarningRate: 1,` | [源码](../../apps/admin/src/api/system/__tests__/market-contracts.test.ts#L26) |
| mobile / pagination.ts | `totalCount: number;` | [源码](../../apps/mobile/src/api/pagination.ts#L5) |
| mobile / pagination.ts | `totalPage: number;` | [源码](../../apps/mobile/src/api/pagination.ts#L6) |
| mobile / core/referral.ts | `rate: number;` | [源码](../../apps/mobile/src/api/core/referral.ts#L8) |
| mobile / core/referral.ts | `level1Rate: string;` | [源码](../../apps/mobile/src/api/core/referral.ts#L14) |
| mobile / core/referral.ts | `level2Rate: string;` | [源码](../../apps/mobile/src/api/core/referral.ts#L15) |
| mobile / core/referral.ts | `level3Rate: string;` | [源码](../../apps/mobile/src/api/core/referral.ts#L16) |
| mobile / core/customer.ts | `balance?: string;` | [源码](../../apps/mobile/src/api/core/customer.ts#L17) |
| mobile / core/customer.ts | `depositTotal?: string;` | [源码](../../apps/mobile/src/api/core/customer.ts#L19) |
| mobile / core/customer.ts | `withdrawTotal?: string;` | [源码](../../apps/mobile/src/api/core/customer.ts#L26) |
| mobile / core/customer.ts | `level1CommissionRate: string;` | [源码](../../apps/mobile/src/api/core/customer.ts#L42) |
| mobile / core/customer.ts | `level1TotalEarned: string;` | [源码](../../apps/mobile/src/api/core/customer.ts#L43) |
| mobile / core/customer.ts | `level2CommissionRate: string;` | [源码](../../apps/mobile/src/api/core/customer.ts#L45) |
| mobile / core/customer.ts | `level2TotalEarned: string;` | [源码](../../apps/mobile/src/api/core/customer.ts#L46) |
| mobile / core/customer.ts | `level3CommissionRate: string;` | [源码](../../apps/mobile/src/api/core/customer.ts#L48) |
| mobile / core/customer.ts | `level3TotalEarned: string;` | [源码](../../apps/mobile/src/api/core/customer.ts#L49) |
| mobile / core/customer.ts | `currentTierRate?: number;` | [源码](../../apps/mobile/src/api/core/customer.ts#L52) |
| mobile / core/customer.ts | `totalTeamSize: string;` | [源码](../../apps/mobile/src/api/core/customer.ts#L59) |
| mobile / core/customer.ts | `depositTotal: string;` | [源码](../../apps/mobile/src/api/core/customer.ts#L65) |
| mobile / core/customer.ts | `withdrawTotal: string;` | [源码](../../apps/mobile/src/api/core/customer.ts#L70) |
| mobile / core/market.ts | `amount: string;` | [源码](../../apps/mobile/src/api/core/market.ts#L20) |
| mobile / core/market.ts | `dailyEarningRate: string;` | [源码](../../apps/mobile/src/api/core/market.ts#L24) |
| mobile / core/market.ts | `amount: string;` | [源码](../../apps/mobile/src/api/core/market.ts#L35) |
| mobile / core/market.ts | `earnedAmount: string;` | [源码](../../apps/mobile/src/api/core/market.ts#L38) |
| mobile / core/market.ts | `earningBalance: string;` | [源码](../../apps/mobile/src/api/core/market.ts#L39) |
| mobile / core/market.ts | `lastEarning: string;` | [源码](../../apps/mobile/src/api/core/market.ts#L42) |
| mobile / core/market.ts | `lastEarningDate: null \| string;` | [源码](../../apps/mobile/src/api/core/market.ts#L43) |
| mobile / core/market.ts | `amount: string;` | [源码](../../apps/mobile/src/api/core/market.ts#L51) |
| mobile / core/market.ts | `earningBalance: string;` | [源码](../../apps/mobile/src/api/core/market.ts#L63) |
| mobile / core/market.ts | `earnedAmount: string;` | [源码](../../apps/mobile/src/api/core/market.ts#L70) |
| mobile / core/market.ts | `earningBalance: string;` | [源码](../../apps/mobile/src/api/core/market.ts#L71) |
| mobile / core/market.ts | `yesterdayEarnings: string;` | [源码](../../apps/mobile/src/api/core/market.ts#L75) |
| mobile / core/market.ts | `amount: string,` | [源码](../../apps/mobile/src/api/core/market.ts#L112) |
| mobile / core/finance.ts | `amount: string;` | [源码](../../apps/mobile/src/api/core/finance.ts#L46) |
| mobile / core/finance.ts | `gift: string;` | [源码](../../apps/mobile/src/api/core/finance.ts#L48) |
| mobile / core/finance.ts | `amounts: DepositAmount[];` | [源码](../../apps/mobile/src/api/core/finance.ts#L52) |
| mobile / core/finance.ts | `gift: string;` | [源码](../../apps/mobile/src/api/core/finance.ts#L60) |
| mobile / core/finance.ts | `paidAmount: string;` | [源码](../../apps/mobile/src/api/core/finance.ts#L62) |
| mobile / core/finance.ts | `principal: string;` | [源码](../../apps/mobile/src/api/core/finance.ts#L63) |
| mobile / core/finance.ts | `amounts: string[];` | [源码](../../apps/mobile/src/api/core/finance.ts#L89) |
| mobile / core/finance.ts | `feeRate: string;` | [源码](../../apps/mobile/src/api/core/finance.ts#L90) |
| mobile / core/finance.ts | `maxAmount: string;` | [源码](../../apps/mobile/src/api/core/finance.ts#L91) |
| mobile / core/finance.ts | `minAmount: string;` | [源码](../../apps/mobile/src/api/core/finance.ts#L92) |
| mobile / core/finance.ts | `amount: string;` | [源码](../../apps/mobile/src/api/core/finance.ts#L103) |
| mobile / core/finance.ts | `fee: string;` | [源码](../../apps/mobile/src/api/core/finance.ts#L106) |
| mobile / core/finance.ts | `netAmount: string;` | [源码](../../apps/mobile/src/api/core/finance.ts#L108) |
| mobile / core/finance.ts | `amount: string;` | [源码](../../apps/mobile/src/api/core/finance.ts#L117) |
| mobile / core/finance.ts | `balanceAfter: string;` | [源码](../../apps/mobile/src/api/core/finance.ts#L118) |
| mobile / core/finance.ts | `balanceBefore: string;` | [源码](../../apps/mobile/src/api/core/finance.ts#L119) |
| mobile / core/finance.ts | `amount: string;` | [源码](../../apps/mobile/src/api/core/finance.ts#L138) |
| mobile / core/finance.ts | `amount: string;` | [源码](../../apps/mobile/src/api/core/finance.ts#L205) |

盘点数量：27 个 SQL DECIMAL 列、148 个 Java BigDecimal 标量字段/常量声明（含2个嵌套字段）、1个金额集合字段、7个泛型Setting定义、129 条前端 API 相关声明线索。数量仅用于复核扫描覆盖，不作为设计收益或运行正确性证据。
