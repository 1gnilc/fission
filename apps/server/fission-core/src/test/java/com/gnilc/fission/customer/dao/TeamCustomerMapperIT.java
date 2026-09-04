package com.gnilc.fission.customer.dao;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.test.autoconfigure.MybatisPlusTest;
import com.gnilc.common.config.MyMetaObjectHandler;
import com.gnilc.common.config.MybatisPlusConfiguration;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.entity.bo.CustomerDirectRegistrationCount;
import com.gnilc.fission.customer.entity.bo.TeamCustomerBo;
import com.gnilc.fission.customer.entity.bo.CustomerTeamCounts;
import com.gnilc.fission.customer.entity.bo.TeamOverviewCounts;
import com.gnilc.fission.customer.entity.vo.CustomerTeamVo;
import com.gnilc.fission.customer.entity.vo.TeamCustomerVo;
import com.gnilc.fission.support.SystemContainerContextInitializer;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Team Customer 自定义 SQL 集成测试。 */
@MybatisPlusTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@ContextConfiguration(
        classes = TeamCustomerMapperIT.MapperConfiguration.class,
        initializers = SystemContainerContextInitializer.class)
@Transactional
class TeamCustomerMapperIT {
    private static final Instant TODAY_START =
            Instant.parse("2026-01-01T00:00:00Z");
    private static final Instant TOMORROW_START =
            Instant.parse("2027-01-01T00:00:00Z");
    /** Customer 持久化依赖。 */
    @Autowired
    private CustomerDao customerDao;

    /** Team Customer 自定义查询依赖。 */
    @Autowired
    private TeamCustomerDao teamCustomerDao;

    /** 测试数据时间调整依赖。 */
    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** 空团队返回全部为零的 Overview 计数。 */
    @Test
    void getOverviewCountsReturnsZeroForAnEmptyTeam() {
        CustomerBo root = insertCustomer("8050000001", "100001", 9101L);

        TeamOverviewCounts counts = teamCustomerDao.getOverviewCounts(
                root.getId(), TODAY_START, TOMORROW_START);

        assertThat(counts.getDirectRegistrationCount()).isZero();
        assertThat(counts.getQualifiedDirectReferralCount()).isZero();
        assertThat(counts.getTotalTeamSize()).isZero();
        assertThat(counts.getLevel1Count()).isZero();
        assertThat(counts.getLevel2Count()).isZero();
        assertThat(counts.getLevel3Count()).isZero();
        assertThat(counts.getEverDepositedCustomerCount()).isZero();
        assertThat(counts.getTodayTeamSize()).isZero();
        assertThat(counts.getTodayNewEverDepositedCustomerCount()).isZero();
        assertThat(counts.getLevel1TotalEarned()).isEqualByComparingTo("0.00");
        assertThat(counts.getLevel2TotalEarned()).isEqualByComparingTo("0.00");
        assertThat(counts.getLevel3TotalEarned()).isEqualByComparingTo("0.00");
    }

    /** Overview 按层级和 L1 Qualification 聚合 Team Customer。 */
    @Test
    void getOverviewCountsAggregatesLevelsAndQualifiedDirectReferrals() {
        CustomerBo root = insertCustomer("8050000011", "100011", 9111L);
        CustomerBo levelOne = insertCustomer("8050000012", "100012", 9112L);
        CustomerBo secondLevelOne = insertCustomer("8050000013", "100013", 9113L);
        CustomerBo levelTwo = insertCustomer("8050000014", "100014", 9114L);
        insertRelationships(List.of(
                relationship(root, levelOne, 1),
                relationship(root, secondLevelOne, 1),
                relationship(root, levelTwo, 2)));
        jdbcTemplate.update("""
                UPDATE nv_team_customer
                   SET qualified = 1
                 WHERE customer_id = ? AND team_customer_id = ?
                """, root.getId(), levelOne.getId());

        TeamOverviewCounts counts = teamCustomerDao.getOverviewCounts(
                root.getId(), TODAY_START, TOMORROW_START);

        assertThat(counts.getDirectRegistrationCount()).isEqualTo(2L);
        assertThat(counts.getQualifiedDirectReferralCount()).isEqualTo(1L);
        assertThat(counts.getTotalTeamSize()).isEqualTo(3L);
        assertThat(counts.getLevel1Count()).isEqualTo(2L);
        assertThat(counts.getLevel2Count()).isEqualTo(1L);
        assertThat(counts.getLevel3Count()).isZero();
        assertThat(counts.getTodayTeamSize()).isEqualTo(3L);
    }

    @Test
    void getCustomerTeamCountsAggregatesEachLevelAndEverDepositedMembers() {
        CustomerBo root = insertCustomer("8050000051", "100051", 9151L);
        CustomerBo levelOneEverDeposited = insertCustomer(
                "8050000052", "100052", 9152L);
        CustomerBo levelOneNotDeposited = insertCustomer(
                "8050000053", "100053", 9153L);
        CustomerBo levelTwoEverDeposited = insertCustomer(
                "8050000054", "100054", 9154L);
        CustomerBo levelThreeNotDeposited = insertCustomer(
                "8050000055", "100055", 9155L);
        insertRelationships(List.of(
                relationship(root, levelOneEverDeposited, 1),
                relationship(root, levelOneNotDeposited, 1),
                relationship(root, levelTwoEverDeposited, 2),
                relationship(root, levelThreeNotDeposited, 3)));
        jdbcTemplate.update("""
                UPDATE nv_customer
                   SET ever_deposited = 1,
                       real_customer = 0,
                       status = 0
                 WHERE id IN (?, ?)
                """, levelOneEverDeposited.getId(), levelTwoEverDeposited.getId());

        CustomerTeamCounts counts = teamCustomerDao.getCustomerTeamCounts(root.getId());

        assertThat(counts.getLevel1TeamCount()).isEqualTo(2L);
        assertThat(counts.getLevel1EverDepositedCustomerCount()).isEqualTo(1L);
        assertThat(counts.getLevel2TeamCount()).isEqualTo(1L);
        assertThat(counts.getLevel2EverDepositedCustomerCount()).isEqualTo(1L);
        assertThat(counts.getLevel3TeamCount()).isEqualTo(1L);
        assertThat(counts.getLevel3EverDepositedCustomerCount()).isZero();
    }

    /** Overview 按触发 Deposit 所属层级聚合 Referral Level Reward。 */
    @Test
    void getOverviewCountsAttributesReferralLevelRewardsToTeamLevels() {
        CustomerBo root = insertCustomer("8050000015", "100015", 9115L);
        CustomerBo levelOne = insertCustomer("8050000016", "100016", 9116L);
        CustomerBo levelTwo = insertCustomer("8050000017", "100017", 9117L);
        insertRelationships(List.of(
                relationship(root, levelOne, 1),
                relationship(root, levelTwo, 2)));
        Long levelOneDepositId = insertPaidDeposit(levelOne, "TEAM-LEVEL-1");
        Long levelTwoDepositId = insertPaidDeposit(levelTwo, "TEAM-LEVEL-2");
        insertReward(root, levelOneDepositId.toString(),
                "REFERRAL_LEVEL_REWARD", "100.25");
        insertReward(root, levelTwoDepositId.toString(),
                "REFERRAL_LEVEL_REWARD", "20.50");
        insertReward(root, levelOneDepositId.toString(),
                "REFERRAL_TIER_REWARD", "13.00");

        TeamOverviewCounts counts = teamCustomerDao.getOverviewCounts(
                root.getId(), TODAY_START, TOMORROW_START);

        assertThat(counts.getLevel1TotalEarned()).isEqualByComparingTo("100.25");
        assertThat(counts.getLevel2TotalEarned()).isEqualByComparingTo("20.50");
        assertThat(counts.getLevel3TotalEarned()).isEqualByComparingTo("0.00");
        assertThat(counts.getEverDepositedCustomerCount()).isEqualTo(2L);
        assertThat(counts.getTodayTeamSize()).isEqualTo(2L);
        assertThat(counts.getTodayNewEverDepositedCustomerCount()).isEqualTo(2L);
    }

    /** Overview 使用调用方提供的 UTC 日界线统计本地“今日”。 */
    @Test
    void getOverviewCountsUsesProvidedDayBoundaries() {
        CustomerBo root = insertCustomer("8050000018", "100018", 9118L);
        CustomerBo beforeStart = insertCustomer("8050000019", "100019", 9119L);
        CustomerBo inDay = insertCustomer("8050000020", "100020", 9120L);
        insertRelationships(List.of(
                relationship(root, beforeStart, 1),
                relationship(root, inDay, 1)));
        insertPaidDeposit(beforeStart, "TEAM-BEFORE-DAY");
        insertPaidDeposit(inDay, "TEAM-IN-DAY");
        jdbcTemplate.update("""
                UPDATE nv_customer
                   SET create_time = CASE id
                       WHEN ? THEN '2026-08-13 23:59:59.000000'
                       ELSE '2026-08-14 00:00:00.000000'
                   END
                 WHERE id IN (?, ?)
                """, beforeStart.getId(), beforeStart.getId(), inDay.getId());
        jdbcTemplate.update("""
                UPDATE nv_deposit deposit_record
                JOIN nv_payment_transaction payment
                  ON payment.type = 'DEPOSIT'
                 AND payment.ref_id = deposit_record.id
                   SET deposit_record.paid_time = CASE payment.transaction_no
                       WHEN 'TEAM-BEFORE-DAY' THEN '2026-08-13 23:59:59.000000'
                       ELSE '2026-08-14 00:00:00.000000'
                   END
                 WHERE payment.transaction_no IN (
                     'TEAM-BEFORE-DAY', 'TEAM-IN-DAY'
                 )
                """);
        jdbcTemplate.update("""
                UPDATE nv_payment_sub_transaction
                   SET create_time = CASE transaction_no
                       WHEN 'TEAM-BEFORE-DAY' THEN '2026-08-13 23:59:59.000000'
                       ELSE '2026-08-14 00:00:00.000000'
                   END
                 WHERE transaction_no IN (
                     'TEAM-BEFORE-DAY', 'TEAM-IN-DAY'
                 )
                """);

        TeamOverviewCounts counts = teamCustomerDao.getOverviewCounts(
                root.getId(),
                Instant.parse("2026-08-14T00:00:00Z"),
                Instant.parse("2026-08-15T00:00:00Z"));

        assertThat(counts.getTodayTeamSize()).isEqualTo(1L);
        assertThat(counts.getTodayNewEverDepositedCustomerCount()).isEqualTo(1L);
    }

    /** 分页查询隔离所属 Customer 和层级，并按注册时间和 ID 倒序。 */
    @Test
    void getTeamCustomerPageFiltersOrdersAndPaginatesRows() {
        CustomerBo root = insertCustomer("8050000021", "100021", 9121L);
        CustomerBo otherRoot = insertCustomer("8050000022", "100022", 9122L);
        CustomerBo older = insertCustomer("8050000023", "100023", 9123L);
        CustomerBo newerId = insertCustomer("8050000024", "100024", 9124L);
        CustomerBo levelTwo = insertCustomer("8050000025", "100025", 9125L);
        CustomerBo otherMember = insertCustomer("8050000026", "100026", 9126L);
        insertRelationships(List.of(
                relationship(root, older, 1),
                relationship(root, newerId, 1),
                relationship(root, levelTwo, 2),
                relationship(otherRoot, otherMember, 1)));
        jdbcTemplate.update("""
                UPDATE nv_customer
                   SET create_time = '2026-08-01 12:00:00.000000'
                 WHERE id IN (?, ?)
                """, older.getId(), newerId.getId());

        IPage<TeamCustomerVo> firstPage = teamCustomerDao.getTeamCustomerPage(
                Page.of(1, 1), root.getId(), 1);
        IPage<TeamCustomerVo> secondPage = teamCustomerDao.getTeamCustomerPage(
                Page.of(2, 1), root.getId(), 1);

        assertThat(firstPage.getTotal()).isEqualTo(2L);
        assertThat(firstPage.getRecords()).singleElement()
                .extracting(TeamCustomerVo::getPhone)
                .isEqualTo(newerId.getPhone());
        assertThat(secondPage.getTotal()).isEqualTo(2L);
        assertThat(secondPage.getRecords()).singleElement()
                .extracting(TeamCustomerVo::getPhone)
                .isEqualTo(older.getPhone());
    }

    /** Admin Team Customer 查询返回未脱敏的完整运营字段。 */
    @Test
    void getCustomerTeamPageReturnsAdministrationFields() {
        CustomerBo root = insertCustomer("8050000031", "100031", 9131L);
        CustomerBo member = insertCustomer("8050000032", "100032", 9132L);
        insertRelationships(List.of(relationship(root, member, 1)));
        jdbcTemplate.update("""
                UPDATE nv_customer
                   SET real_customer = 0,
                       status = 0,
                       deposit_total = 123.45,
                       withdraw_total = 67.89
                 WHERE id = ?
                """, member.getId());
        jdbcTemplate.update("""
                UPDATE nv_team_customer
                   SET qualified = 1
                 WHERE customer_id = ? AND team_customer_id = ?
                """, root.getId(), member.getId());

        IPage<CustomerTeamVo> page = teamCustomerDao.getCustomerTeamPage(
                Page.of(1, 20), root.getId(), 1);

        assertThat(page.getRecords()).singleElement().satisfies(teamCustomer -> {
            assertThat(teamCustomer.getId()).isEqualTo(member.getId());
            assertThat(teamCustomer.getDialCode()).isEqualTo("234");
            assertThat(teamCustomer.getPhone()).isEqualTo("8050000032");
            assertThat(teamCustomer.getNickname()).isEqualTo("8050000032");
            assertThat(teamCustomer.getRealCustomer()).isFalse();
            assertThat(teamCustomer.getStatus()).isFalse();
            assertThat(teamCustomer.getDepositTotal()).isEqualByComparingTo("123.45");
            assertThat(teamCustomer.getWithdrawTotal()).isEqualByComparingTo("67.89");
            assertThat(teamCustomer.getQualified()).isTrue();
        });
    }

    /** L1 直接注册人数按多个团队所属 Customer 一次聚合，忽略非 L1 关系。 */
    @Test
    void getDirectRegistrationCountsAggregatesLevelOneRelationshipsInOneQuery() {
        CustomerBo firstRoot = insertCustomer("8050000041", "100041", 9141L);
        CustomerBo secondRoot = insertCustomer("8050000042", "100042", 9142L);
        CustomerBo withoutTeam = insertCustomer("8050000043", "100043", 9143L);
        CustomerBo firstMember = insertCustomer("8050000044", "100044", 9144L);
        CustomerBo secondMember = insertCustomer("8050000045", "100045", 9145L);
        CustomerBo levelTwoMember = insertCustomer("8050000046", "100046", 9146L);
        insertRelationships(List.of(
                relationship(firstRoot, firstMember, 1),
                relationship(firstRoot, secondMember, 1),
                relationship(firstRoot, levelTwoMember, 2),
                relationship(secondRoot, levelTwoMember, 1)));

        List<CustomerDirectRegistrationCount> counts =
                teamCustomerDao.getDirectRegistrationCounts(List.of(
                        firstRoot.getId(), secondRoot.getId(), withoutTeam.getId()));

        assertThat(counts)
                .extracting(
                        CustomerDirectRegistrationCount::getCustomerId,
                        CustomerDirectRegistrationCount::getDirectRegistrationCount)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple(firstRoot.getId(), 2L),
                        org.assertj.core.groups.Tuple.tuple(secondRoot.getId(), 1L));
    }

    /** 创建 Team Customer SQL 测试使用的 Customer。 */
    private CustomerBo insertCustomer(String phone, String invitationCode, Long userId) {
        CustomerBo customer = new CustomerBo();
        customer.setUserId(userId);
        customer.setDialCode("234");
        customer.setPhone(phone);
        customer.setPassword("hash");
        customer.setNickname(phone);
        customer.setStatus(true);
        customer.setInvitationCode(invitationCode);
        customer.setRegIp("127.0.0.1");
        customerDao.insert(customer);
        return customer;
    }

    /** 创建一条 Team Customer 关系。 */
    private TeamCustomerBo relationship(CustomerBo root, CustomerBo member, int level) {
        TeamCustomerBo relationship = new TeamCustomerBo();
        relationship.setCustomerId(root.getId());
        relationship.setTeamCustomerId(member.getId());
        relationship.setLevel(level);
        return relationship;
    }

    /** 持久化 Team Customer 关系测试数据。 */
    private void insertRelationships(List<TeamCustomerBo> relationships) {
        for (TeamCustomerBo relationship : relationships) {
            assertThat(teamCustomerDao.insert(relationship)).isEqualTo(1);
        }
    }

    private Long insertPaidDeposit(CustomerBo customer, String transactionNo) {
        jdbcTemplate.update("""
                INSERT INTO nv_deposit (
                    create_time, customer_id, principal, gift, paid_amount,
                    status, paid_time
                ) VALUES (UTC_TIMESTAMP(6), ?, 100.00, 0.00, 100.00,
                          'PAID', UTC_TIMESTAMP(6))
                """, customer.getId());
        Long depositId = jdbcTemplate.queryForObject(
                "SELECT LAST_INSERT_ID()", Long.class);
        jdbcTemplate.update("""
                INSERT INTO nv_payment_transaction (
                    create_time, type, ref_id, operation, transaction_no,
                    status, amount, initiated_at, callback_url, channel_title,
                    completion_source, completion_time
                ) VALUES (
                    UTC_TIMESTAMP(6), 'DEPOSIT', ?, 'COLLECTION', ?,
                    'COMPLETED', 100.00, UTC_TIMESTAMP(),
                    'https://api.example.test/provider-callback/collection/test',
                    'Test Channel', 'PROVIDER', UTC_TIMESTAMP(6)
                )
                """, depositId, transactionNo);
        jdbcTemplate.update("""
                INSERT INTO nv_payment_sub_transaction (
                    create_time, transaction_no, payment_type, outcome,
                    payment_no, amount
                ) VALUES (
                    UTC_TIMESTAMP(6), ?, 'INITIAL', 'SUCCEEDED', UUID(), 100.00
                )
                """, transactionNo);
        jdbcTemplate.update(
                "UPDATE nv_customer SET ever_deposited = 1 WHERE id = ?",
                customer.getId());
        return depositId;
    }

    private void insertReward(
            CustomerBo customer,
            String ref,
            String type,
            String amount) {
        jdbcTemplate.update("""
                INSERT INTO nv_customer_ledger (
                    create_time, customer_id, amount, direction, type, ref,
                    balance_before, balance_after
                ) VALUES (UTC_TIMESTAMP(6), ?, ?, 'INCOME', ?, ?, 0.00, ?)
                """, customer.getId(), amount, type, ref, amount);
    }

    /** 仅加载 Team Customer Mapper 测试所需的持久化配置。 */
    @Configuration(proxyBeanMethods = false)
    @MapperScan("com.gnilc.fission.customer.dao")
    @Import({MybatisPlusConfiguration.class, MyMetaObjectHandler.class})
    static class MapperConfiguration {
    }
}
