package com.gnilc.fission.customer.service;

import com.gnilc.fission.customer.dao.CustomerDao;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.fission.support.SystemTestApplication;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import com.gnilc.common.exception.UnknownErrorException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Team Customer 服务持久化集成测试。 */
@SpringBootTest(classes = SystemTestApplication.class)
@ActiveProfiles("test")
@ContextConfiguration(initializers = SystemContainerContextInitializer.class)
class TeamCustomerServiceIT {
    /** Customer 测试数据持久化依赖。 */
    @Autowired
    private CustomerDao customerDao;

    /** Team Customer 被测服务。 */
    @Autowired
    private TeamCustomerService teamCustomerService;

    /** 数据库结果验证依赖。 */
    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** 当前测试创建的 Customer ID。 */
    private final List<Long> customerIds = new ArrayList<>();

    /** 每个测试后清理已提交的关系和 Customer。 */
    @AfterEach
    void tearDown() {
        if (!customerIds.isEmpty()) {
            jdbcTemplate.update("DELETE FROM nv_team_customer WHERE customer_id IN ("
                    + placeholders(customerIds.size())
                    + ") OR team_customer_id IN ("
                    + placeholders(customerIds.size())
                    + ")", joinedIds());
            jdbcTemplate.update("DELETE FROM nv_customer WHERE id IN ("
                    + placeholders(customerIds.size()) + ")", customerIds.toArray());
        }
    }

    /** Relationship 写操作独立提交，并在批量持久化失败时整体回滚。 */
    @Test
    void createRelationshipsCommitsAndRollsBackThroughItsOwnTransaction() {
        CustomerBo firstAncestor = customer("2025550101", "111111", 9011L);
        CustomerBo secondAncestor = customer("2025550103", "333333", 9013L);
        CustomerBo referred = customer("2025550102", "222222", 9012L);
        insert(firstAncestor);
        insert(secondAncestor);
        insert(referred);

        teamCustomerService.createRelationships(
                List.of(firstAncestor.getId()), referred.getId());

        assertThat(jdbcTemplate.queryForObject("""
                SELECT create_time
                  FROM nv_team_customer
                 WHERE customer_id = ? AND team_customer_id = ?
                """, LocalDateTime.class, firstAncestor.getId(), referred.getId())).isNotNull();

        assertThatThrownBy(() -> teamCustomerService.createRelationships(
                List.of(secondAncestor.getId(), firstAncestor.getId()), referred.getId()))
                .isInstanceOf(UnknownErrorException.class)
                .hasMessage("Customer registration could not be completed.");
        assertThat(jdbcTemplate.queryForObject("""
                SELECT COUNT(*)
                  FROM nv_team_customer
                 WHERE customer_id = ? AND team_customer_id = ?
                """, Integer.class, secondAncestor.getId(), referred.getId())).isZero();
    }

    /** 持久化 Customer 并登记清理 ID。 */
    private void insert(CustomerBo customer) {
        customerDao.insert(customer);
        customerIds.add(customer.getId());
    }

    /** 创建 Customer 测试数据。 */
    private CustomerBo customer(String phone, String invitationCode, Long userId) {
        CustomerBo customer = new CustomerBo();
        customer.setUserId(userId);
        customer.setDialCode("1");
        customer.setPhone(phone);
        customer.setPassword("hash");
        customer.setNickname(phone);
        customer.setStatus(true);
        customer.setInvitationCode(invitationCode);
        customer.setRegIp("127.0.0.1");
        return customer;
    }

    private String placeholders(int size) {
        return String.join(",", java.util.Collections.nCopies(size, "?"));
    }

    private Object[] joinedIds() {
        List<Long> joined = new ArrayList<>(customerIds.size() * 2);
        joined.addAll(customerIds);
        joined.addAll(customerIds);
        return joined.toArray();
    }
}
