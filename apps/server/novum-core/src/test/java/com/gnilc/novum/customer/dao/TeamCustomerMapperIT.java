package com.gnilc.novum.customer.dao;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.test.autoconfigure.MybatisPlusTest;
import com.gnilc.common.config.MyMetaObjectHandler;
import com.gnilc.common.config.MybatisPlusConfiguration;
import com.gnilc.novum.customer.entity.bo.CustomerBo;
import com.gnilc.novum.customer.entity.bo.TeamCustomerBo;
import com.gnilc.novum.customer.entity.bo.TeamOverviewCounts;
import com.gnilc.novum.customer.entity.vo.TeamCustomerVo;
import com.gnilc.novum.support.SystemContainerContextInitializer;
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

        TeamOverviewCounts counts = teamCustomerDao.getOverviewCounts(root.getId());

        assertThat(counts.getDirectRegistrationCount()).isZero();
        assertThat(counts.getQualifiedDirectReferralCount()).isZero();
        assertThat(counts.getTotalTeamSize()).isZero();
        assertThat(counts.getLevel1Count()).isZero();
        assertThat(counts.getLevel2Count()).isZero();
        assertThat(counts.getLevel3Count()).isZero();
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

        TeamOverviewCounts counts = teamCustomerDao.getOverviewCounts(root.getId());

        assertThat(counts.getDirectRegistrationCount()).isEqualTo(2L);
        assertThat(counts.getQualifiedDirectReferralCount()).isEqualTo(1L);
        assertThat(counts.getTotalTeamSize()).isEqualTo(3L);
        assertThat(counts.getLevel1Count()).isEqualTo(2L);
        assertThat(counts.getLevel2Count()).isEqualTo(1L);
        assertThat(counts.getLevel3Count()).isZero();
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

    /** 仅加载 Team Customer Mapper 测试所需的持久化配置。 */
    @Configuration(proxyBeanMethods = false)
    @MapperScan("com.gnilc.novum.customer.dao")
    @Import({MybatisPlusConfiguration.class, MyMetaObjectHandler.class})
    static class MapperConfiguration {
    }
}
