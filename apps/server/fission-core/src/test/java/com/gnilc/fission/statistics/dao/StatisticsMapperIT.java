package com.gnilc.fission.statistics.dao;

import com.gnilc.fission.statistics.model.StatisticsOverviewVo;
import com.gnilc.fission.statistics.model.StatisticsRangeSummaryVo;
import com.gnilc.fission.statistics.model.StatisticsTrendPointVo;
import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.fission.support.SystemTestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** 运营统计 MySQL 聚合合同测试。 */
@SpringBootTest(classes = SystemTestApplication.class)
@ActiveProfiles("test")
@ContextConfiguration(initializers = SystemContainerContextInitializer.class)
@Transactional
class StatisticsMapperIT {
    private static final Instant FROM = Instant.parse("2026-08-28T00:00:00Z");
    private static final Instant TO = Instant.parse("2026-08-28T23:59:59.999999Z");

    @Autowired
    private StatisticsDao statisticsDao;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void returnsZeroMetricsAndEveryBucketWhenNoCustomersContribute() {
        jdbc.update("UPDATE nv_customer SET real_customer = 0");
        Instant secondBucketStart = Instant.parse("2026-08-28T12:00:00Z");

        StatisticsOverviewVo overview = statisticsDao.selectOverview(FROM, TO);
        StatisticsRangeSummaryVo summary = statisticsDao.selectRangeSummary(FROM, TO);
        List<StatisticsTrendPointVo> points = statisticsDao.selectTrend(List.of(
                new StatisticsBucket(0, FROM, FROM, secondBucketStart, false),
                new StatisticsBucket(1, secondBucketStart, secondBucketStart, TO, true)));

        assertThat(overview).isNotNull();
        assertThat(overview).extracting(
                StatisticsOverviewVo::getTodayNewCustomerCount,
                StatisticsOverviewVo::getTotalCustomerCount,
                StatisticsOverviewVo::getTodayInvitedRegistrationCustomerCount,
                StatisticsOverviewVo::getTotalInvitedRegistrationCustomerCount,
                StatisticsOverviewVo::getTodayInvitedEverDepositedCustomerCount,
                StatisticsOverviewVo::getTotalInvitedEverDepositedCustomerCount,
                StatisticsOverviewVo::getTodayDepositCustomerCount,
                StatisticsOverviewVo::getTotalDepositCustomerCount,
                StatisticsOverviewVo::getTodayFirstDepositCustomerCount,
                StatisticsOverviewVo::getTodayActiveCustomerCount)
                .containsOnly(0L);
        assertThat(new BigDecimal[]{
                overview.getTodayDepositAmount(), overview.getTotalDepositAmount(),
                overview.getTodayWithdrawalAmount(), overview.getTotalWithdrawalAmount(),
                overview.getTodayWorkEarningAmount(), overview.getTotalWorkEarningAmount()
        }).allSatisfy(amount -> assertThat(amount).isEqualByComparingTo(BigDecimal.ZERO));
        assertThat(statisticsDao.selectOnlineCustomerIds()).isEmpty();

        assertThat(summary).isNotNull();
        assertThat(summary).extracting(
                StatisticsRangeSummaryVo::getNewCustomerCount,
                StatisticsRangeSummaryVo::getDepositCustomerCount,
                StatisticsRangeSummaryVo::getFirstDepositCustomerCount,
                StatisticsRangeSummaryVo::getActiveCustomerCount)
                .containsOnly(0L);
        assertThat(summary.getDepositAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(summary.getWithdrawalAmount()).isEqualByComparingTo(BigDecimal.ZERO);

        assertThat(points).extracting(StatisticsTrendPointVo::getBucketStart)
                .containsExactly(FROM, secondBucketStart);
        assertThat(points).allSatisfy(point -> {
            assertThat(point).extracting(
                    StatisticsTrendPointVo::getNewCustomerCount,
                    StatisticsTrendPointVo::getDepositCustomerCount,
                    StatisticsTrendPointVo::getFirstDepositCustomerCount,
                    StatisticsTrendPointVo::getActiveCustomerCount)
                    .containsOnly(0L);
            assertThat(point.getDepositAmount()).isEqualByComparingTo(BigDecimal.ZERO);
            assertThat(point.getWithdrawalAmount()).isEqualByComparingTo(BigDecimal.ZERO);
        });
    }

    /** 实际 SQL 使用当前真实客户分类回溯过滤；禁用登录不抹去仍属真实客户的历史贡献。 */
    @Test
    void aggregatesCurrentRealCustomersAndKeepsDisabledCustomerHistory() {
        jdbc.update("UPDATE nv_customer SET real_customer = 0");
        Long firstToday = insertCustomer(
                9901L, "8059900001", "990001", true, true,
                "2026-08-28 00:00:00.000000");
        Long returningDisabled = insertCustomer(
                9902L, "8059900002", "990002", true, false,
                "2026-08-01 00:00:00.000000");
        Long excluded = insertCustomer(
                9903L, "8059900003", "990003", false, true,
                "2026-08-28 02:00:00.000000");

        insertDepositPayment(firstToday, "STAT-A", "INITIAL", "100.25",
                "2026-08-28 01:00:00.000000");
        insertDepositPayment(returningDisabled, "STAT-B", "INITIAL", "50.00",
                "2026-08-20 01:00:00.000000");
        insertDepositSubTransaction("STAT-B", "REPEAT", "20.00",
                "2026-08-28 13:00:00.000000");
        insertDepositPayment(excluded, "STAT-X", "INITIAL", "999.00",
                "2026-08-28 03:00:00.000000");

        insertWithdrawal(firstToday, "40.00", "2026-08-28 14:00:00.000000");
        insertWithdrawal(excluded, "900.00", "2026-08-28 15:00:00.000000");
        insertActivity(firstToday, "2026-08-28 01:00:00.000000");
        insertActivity(returningDisabled, "2026-08-28 13:00:00.000000");
        insertActivity(excluded, "2026-08-28 03:00:00.000000");
        insertEarning(firstToday, "STAT-EARN-A", "7.50",
                "2026-08-28 05:00:00.000000", "2026-08-28");
        insertEarning(returningDisabled, "STAT-EARN-B", "3.00",
                "2026-08-20 05:00:00.000000", "2026-08-20");
        insertEarning(excluded, "STAT-EARN-X", "99.00",
                "2026-08-28 06:00:00.000000", "2026-08-28");

        StatisticsOverviewVo overview = statisticsDao.selectOverview(FROM, TO);
        StatisticsRangeSummaryVo range = statisticsDao.selectRangeSummary(FROM, TO);
        List<StatisticsTrendPointVo> trend = statisticsDao.selectTrend(List.of(
                new StatisticsBucket(
                        0, FROM, FROM,
                        Instant.parse("2026-08-28T12:00:00Z"), false),
                new StatisticsBucket(
                        1, Instant.parse("2026-08-28T12:00:00Z"),
                        Instant.parse("2026-08-28T12:00:00Z"), TO, true)));

        assertThat(overview.getTodayNewCustomerCount()).isEqualTo(1L);
        assertThat(overview.getTotalCustomerCount()).isEqualTo(2L);
        assertThat(overview.getTodayDepositCustomerCount()).isEqualTo(2L);
        assertThat(overview.getTotalDepositCustomerCount()).isEqualTo(2L);
        assertThat(overview.getTodayFirstDepositCustomerCount()).isEqualTo(1L);
        assertThat(overview.getTodayDepositAmount()).isEqualByComparingTo("120.25");
        assertThat(overview.getTotalDepositAmount()).isEqualByComparingTo("170.25");
        assertThat(overview.getTodayWithdrawalAmount()).isEqualByComparingTo("40.00");
        assertThat(overview.getTotalWithdrawalAmount()).isEqualByComparingTo("40.00");
        assertThat(overview.getTodayActiveCustomerCount()).isEqualTo(2L);
        assertThat(overview.getTodayWorkEarningAmount()).isEqualByComparingTo("7.50");
        assertThat(overview.getTotalWorkEarningAmount()).isEqualByComparingTo("10.50");
        assertThat(statisticsDao.selectOnlineCustomerIds()).containsExactly(firstToday);

        assertThat(range.getNewCustomerCount()).isEqualTo(1L);
        assertThat(range.getDepositCustomerCount()).isEqualTo(2L);
        assertThat(range.getFirstDepositCustomerCount()).isEqualTo(1L);
        assertThat(range.getDepositAmount()).isEqualByComparingTo("120.25");
        assertThat(range.getWithdrawalAmount()).isEqualByComparingTo("40.00");
        assertThat(range.getActiveCustomerCount()).isEqualTo(2L);

        assertThat(trend).hasSize(2);
        assertThat(trend.get(0).getNewCustomerCount()).isEqualTo(1L);
        assertThat(trend.get(0).getDepositCustomerCount()).isEqualTo(1L);
        assertThat(trend.get(0).getFirstDepositCustomerCount()).isEqualTo(1L);
        assertThat(trend.get(0).getDepositAmount()).isEqualByComparingTo("100.25");
        assertThat(trend.get(0).getActiveCustomerCount()).isEqualTo(1L);
        assertThat(trend.get(1).getDepositCustomerCount()).isEqualTo(1L);
        assertThat(trend.get(1).getFirstDepositCustomerCount()).isZero();
        assertThat(trend.get(1).getDepositAmount()).isEqualByComparingTo("20.00");
        assertThat(trend.get(1).getWithdrawalAmount()).isEqualByComparingTo("40.00");
        assertThat(trend.get(1).getActiveCustomerCount()).isEqualTo(1L);
    }

    /** 邀请注册看推荐人的当前分类，不要求被邀请人也为真实客户，与邀请已充值人数口径分开验证。 */
    @Test
    void countsDirectRegistrationsFromCurrentRealReferrers() {
        jdbc.update("UPDATE nv_customer SET real_customer = 0");
        Long realDisabledReferrer = insertCustomer(
                9911L, "8059900011", "990011", true, false,
                "2026-08-01 00:00:00.000000");
        Long nonRealReferrer = insertCustomer(
                9912L, "8059900012", "990012", false, true,
                "2026-08-01 00:00:00.000000");
        Long deletedRealReferrer = insertCustomer(
                9913L, "8059900013", "990013", true, true,
                "2026-08-01 00:00:00.000000");
        jdbc.update("UPDATE nv_customer SET del = 1 WHERE id = ?", deletedRealReferrer);

        insertCustomer(
                9914L, "8059900014", "990014", false, false,
                "2026-08-28 00:00:00.000000", realDisabledReferrer);
        insertCustomer(
                9915L, "8059900015", "990015", true, true,
                "2026-08-28 23:59:59.999999", realDisabledReferrer);
        insertCustomer(
                9916L, "8059900016", "990016", true, true,
                "2026-08-01 00:00:00.000000", realDisabledReferrer);
        insertCustomer(
                9917L, "8059900017", "990017", true, true,
                "2026-08-28 12:00:00.000000", nonRealReferrer);
        insertCustomer(
                9918L, "8059900018", "990018", true, true,
                "2026-08-28 12:00:00.000000", deletedRealReferrer);
        Long deletedInvitee = insertCustomer(
                9919L, "8059900019", "990019", true, true,
                "2026-08-28 12:00:00.000000", realDisabledReferrer);
        jdbc.update("UPDATE nv_customer SET del = 1 WHERE id = ?", deletedInvitee);
        insertCustomer(
                9920L, "8059900020", "990020", true, true,
                "2026-08-28 12:00:00.000000");

        StatisticsOverviewVo included = statisticsDao.selectOverview(FROM, TO);

        assertThat(included.getTodayInvitedRegistrationCustomerCount()).isEqualTo(2L);
        assertThat(included.getTotalInvitedRegistrationCustomerCount()).isEqualTo(3L);

        jdbc.update("UPDATE nv_customer SET real_customer = 0 WHERE id = ?",
                realDisabledReferrer);

        StatisticsOverviewVo reclassified = statisticsDao.selectOverview(FROM, TO.minusNanos(1));

        assertThat(reclassified.getTodayInvitedRegistrationCustomerCount()).isZero();
        assertThat(reclassified.getTotalInvitedRegistrationCustomerCount()).isZero();

        jdbc.update("UPDATE nv_customer SET real_customer = 1 WHERE id = ?",
                realDisabledReferrer);

        StatisticsOverviewVo restored = statisticsDao.selectOverview(FROM.minusNanos(1), TO);

        assertThat(restored.getTodayInvitedRegistrationCustomerCount()).isEqualTo(2L);
        assertThat(restored.getTotalInvitedRegistrationCustomerCount()).isEqualTo(3L);
    }

    @Test
    void countsInvitedEverDepositedCustomersFromBothCurrentRealClassifications() {
        jdbc.update("UPDATE nv_customer SET real_customer = 0");
        Long realReferrer = insertCustomer(
                9921L, "8059900021", "990021", true, false,
                "2026-08-01 00:00:00.000000");
        Long nonRealReferrer = insertCustomer(
                9922L, "8059900022", "990022", false, true,
                "2026-08-01 00:00:00.000000");
        Long firstDepositedToday = insertCustomer(
                9923L, "8059900023", "990023", true, false,
                "2026-08-01 00:00:00.000000", realReferrer);
        Long firstDepositedEarlier = insertCustomer(
                9924L, "8059900024", "990024", true, true,
                "2026-08-01 00:00:00.000000", realReferrer);
        Long nonRealInvitee = insertCustomer(
                9925L, "8059900025", "990025", false, true,
                "2026-08-01 00:00:00.000000", realReferrer);
        Long nonRealReferrerInvitee = insertCustomer(
                9926L, "8059900026", "990026", true, true,
                "2026-08-01 00:00:00.000000", nonRealReferrer);
        Long referrerless = insertCustomer(
                9927L, "8059900027", "990027", true, true,
                "2026-08-01 00:00:00.000000");
        Long notEverDeposited = insertCustomer(
                9928L, "8059900028", "990028", true, true,
                "2026-08-01 00:00:00.000000", realReferrer);
        Long preservedEverDeposited = insertCustomer(
                9929L, "8059900029", "990029", true, true,
                "2026-08-01 00:00:00.000000", realReferrer);

        insertDepositPayment(firstDepositedToday, "STAT-INVITE-A", "INITIAL", "10.00",
                "2026-08-28 00:00:00.000000");
        insertDepositSubTransaction("STAT-INVITE-A", "REPEAT", "5.00",
                "2026-08-28 23:59:59.999999");
        insertDepositPayment(firstDepositedEarlier, "STAT-INVITE-B", "INITIAL", "10.00",
                "2026-08-20 01:00:00.000000");
        insertDepositSubTransaction("STAT-INVITE-B", "REPEAT", "5.00",
                "2026-08-28 12:00:00.000000");
        insertDepositPayment(nonRealInvitee, "STAT-INVITE-C", "INITIAL", "10.00",
                "2026-08-28 01:00:00.000000");
        insertDepositPayment(nonRealReferrerInvitee, "STAT-INVITE-D", "INITIAL", "10.00",
                "2026-08-28 01:00:00.000000");
        insertDepositPayment(referrerless, "STAT-INVITE-E", "INITIAL", "10.00",
                "2026-08-28 01:00:00.000000");
        insertDepositPayment(notEverDeposited, "STAT-INVITE-F", "INITIAL", "10.00",
                "2026-08-28 01:00:00.000000");
        jdbc.update("UPDATE nv_customer SET ever_deposited = 1 WHERE id IN (?, ?, ?, ?, ?, ?)",
                firstDepositedToday, firstDepositedEarlier, nonRealInvitee,
                nonRealReferrerInvitee, referrerless, preservedEverDeposited);

        StatisticsOverviewVo included = statisticsDao.selectOverview(FROM, TO);

        assertThat(included.getTodayInvitedEverDepositedCustomerCount()).isEqualTo(1L);
        assertThat(included.getTotalInvitedEverDepositedCustomerCount()).isEqualTo(3L);

        jdbc.update("UPDATE nv_customer SET real_customer = 0 WHERE id = ?", realReferrer);

        StatisticsOverviewVo referrerExcluded = statisticsDao.selectOverview(FROM, TO.minusNanos(1));

        assertThat(referrerExcluded.getTodayInvitedEverDepositedCustomerCount()).isZero();
        assertThat(referrerExcluded.getTotalInvitedEverDepositedCustomerCount()).isZero();

        jdbc.update("UPDATE nv_customer SET real_customer = 1 WHERE id = ?", realReferrer);
        jdbc.update("UPDATE nv_customer SET real_customer = 0 WHERE id = ?",
                firstDepositedToday);

        StatisticsOverviewVo inviteeExcluded = statisticsDao.selectOverview(FROM.minusNanos(1), TO);

        assertThat(inviteeExcluded.getTodayInvitedEverDepositedCustomerCount()).isZero();
        assertThat(inviteeExcluded.getTotalInvitedEverDepositedCustomerCount()).isEqualTo(2L);

        jdbc.update("UPDATE nv_customer SET real_customer = 1 WHERE id = ?",
                firstDepositedToday);

        StatisticsOverviewVo restored = statisticsDao.selectOverview(
                FROM.minusNanos(1), TO.minusNanos(1));

        assertThat(restored.getTodayInvitedEverDepositedCustomerCount()).isEqualTo(1L);
        assertThat(restored.getTotalInvitedEverDepositedCustomerCount()).isEqualTo(3L);
    }

    @Test
    void countsInvitedEverDepositedTodayFromPaidDepositEvidence() {
        jdbc.update("UPDATE nv_customer SET real_customer = 0");
        Long referrer = insertCustomer(
                9931L, "8059900031", "990031", true, true,
                "2026-08-01 00:00:00.000000");
        Long invitedCustomer = insertCustomer(
                9932L, "8059900032", "990032", true, true,
                "2026-08-01 00:00:00.000000", referrer);
        jdbc.update("UPDATE nv_customer SET ever_deposited = 1 WHERE id = ?",
                invitedCustomer);
        jdbc.update("""
                INSERT INTO nv_deposit (
                    create_time, customer_id, principal, gift, paid_amount,
                    status, paid_time
                ) VALUES (?, ?, 10.00, 0.00, 10.00, 'PAID', ?)
                """, "2026-08-28 12:00:00.000000", invitedCustomer,
                "2026-08-28 12:00:00.000000");

        StatisticsOverviewVo overview = statisticsDao.selectOverview(FROM, TO);

        assertThat(overview.getTodayInvitedEverDepositedCustomerCount()).isEqualTo(1L);
        assertThat(overview.getTotalInvitedEverDepositedCustomerCount()).isEqualTo(1L);
    }

    /** 活动事实只有 UTC 小时精度；部分小时相交即纳入，但不能把桶内去重人数相加当区间总人数。 */
    @Test
    void partialRangesCountIntersectingCustomerActivityHours() {
        jdbc.update("UPDATE nv_customer SET real_customer = 0");
        Long customerId = insertCustomer(
                9910L, "8059900010", "990010", true, true,
                "2026-08-01 00:00:00.000000");
        insertActivity(customerId, "2026-08-28 10:00:00.000000");
        Instant from = Instant.parse("2026-08-28T10:30:00Z");
        Instant to = Instant.parse("2026-08-28T10:45:00Z");

        StatisticsRangeSummaryVo range = statisticsDao.selectRangeSummary(from, to);
        List<StatisticsTrendPointVo> trend = statisticsDao.selectTrend(List.of(
                new StatisticsBucket(0,
                        Instant.parse("2026-08-28T10:00:00Z"),
                        from, to, true)));

        assertThat(range.getActiveCustomerCount()).isEqualTo(1L);
        assertThat(trend).singleElement()
                .extracting(StatisticsTrendPointVo::getActiveCustomerCount)
                .isEqualTo(1L);
    }

    private Long insertCustomer(
            long userId,
            String phone,
            String invitationCode,
            boolean realCustomer,
            boolean status,
            String createTime) {
        return insertCustomer(
                userId, phone, invitationCode, realCustomer, status, createTime, null);
    }

    private Long insertCustomer(
            long userId,
            String phone,
            String invitationCode,
            boolean realCustomer,
            boolean status,
            String createTime,
            Long referrerId) {
        jdbc.update("""
                INSERT INTO nv_customer (
                    del, create_time, user_id, dial_code, phone, password,
                    nickname, status, real_customer, invitation_code, referrer_id, reg_ip
                ) VALUES (0, ?, ?, '234', ?, 'hash', ?, ?, ?, ?, ?, '127.0.0.1')
                """, createTime, userId, phone, phone, status, realCustomer,
                invitationCode, referrerId);
        return jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
    }

    private void insertDepositPayment(
            Long customerId,
            String transactionNo,
            String paymentType,
            String amount,
            String createTime) {
        jdbc.update("""
                INSERT INTO nv_deposit (
                    create_time, customer_id, principal, gift, paid_amount,
                    status, paid_time
                ) VALUES (?, ?, 100.00, 0.00, ?, 'PAID', ?)
                """, createTime, customerId, amount, createTime);
        Long depositId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        jdbc.update("""
                INSERT INTO nv_payment_transaction (
                    create_time, type, ref_id, operation, transaction_no,
                    status, amount, initiated_at, callback_url, channel_title,
                    completion_source, completion_time
                ) VALUES (?, 'DEPOSIT', ?, 'COLLECTION', ?, 'COMPLETED', ?, ?,
                          'https://example.test/callback', 'Statistics', 'PROVIDER', ?)
                """, createTime, depositId, transactionNo, amount, createTime, createTime);
        insertDepositSubTransaction(transactionNo, paymentType, amount, createTime);
    }

    private void insertDepositSubTransaction(
            String transactionNo,
            String paymentType,
            String amount,
            String createTime) {
        jdbc.update("""
                INSERT INTO nv_payment_sub_transaction (
                    create_time, transaction_no, payment_type, outcome,
                    payment_no, amount, provider_amount
                ) VALUES (?, ?, ?, 'SUCCEEDED', UUID(), ?, ?)
                """, createTime, transactionNo, paymentType, amount, amount);
    }

    private void insertWithdrawal(Long customerId, String amount, String paidTime) {
        jdbc.update("""
                INSERT INTO nv_withdrawal (
                    create_time, customer_id, payment_bank_id, account_holder,
                    account_number, bank_name, amount, fee, net_amount,
                    status, paid_time
                ) VALUES (?, ?, 1, 'Ada', '1234567890', 'Bank', ?, 0.00, ?,
                          'PAID', ?)
                """, paidTime, customerId, amount, amount, paidTime);
    }

    private void insertActivity(Long customerId, String activeHour) {
        jdbc.update("""
                INSERT INTO nv_customer_activity_hour (
                    create_time, customer_id, active_hour
                ) VALUES (?, ?, ?)
                """, activeHour, customerId, activeHour);
    }

    private void insertEarning(
            Long customerId,
            String orderNo,
            String amount,
            String createTime,
            String workDate) {
        jdbc.update("""
                INSERT INTO nv_product_category (
                    del, create_time, name, code
                ) VALUES (0, ?, ?, ?)
                """, createTime, orderNo, orderNo.replace('-', '_'));
        Long categoryId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        jdbc.update("""
                INSERT INTO nv_product (
                    del, create_time, category_id, name, image, period_days,
                    amount, daily_earning_rate, level, status
                ) VALUES (0, ?, ?, ?, 'images/statistics.webp', 30,
                          100.00, 1.00, 1, 'ENABLED')
                """, createTime, categoryId, orderNo);
        Long productId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        jdbc.update("""
                INSERT INTO nv_customer_product_order (
                    del, create_time, order_no, customer_id, product_id,
                    start_time, end_time, amount, earned_amount, earning_balance,
                    last_earning, last_earning_date
                ) VALUES (0, ?, ?, ?, ?, ?, '2027-08-28 00:00:00.000000',
                          100.00, ?, ?, ?, ?)
                """, createTime, orderNo, customerId, productId, createTime,
                amount, amount, amount, workDate);
        Long orderId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
        jdbc.update("""
                INSERT INTO nv_customer_product_ledger (
                    del, create_time, order_id, order_no, customer_id,
                    product_id, level, type, amount, work_date
                ) VALUES (0, ?, ?, ?, ?, ?, 1, 1, ?, ?)
                """, createTime, orderId, orderNo, customerId, productId, amount, workDate);
    }
}
