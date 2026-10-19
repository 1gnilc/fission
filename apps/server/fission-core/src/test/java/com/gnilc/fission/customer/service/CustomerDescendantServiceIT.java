package com.gnilc.fission.customer.service;

import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.customer.entity.dto.CustomerDescendantPageDto;
import com.gnilc.fission.customer.entity.vo.CustomerDescendantVo;
import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.fission.support.SystemTestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;

@SpringBootTest(classes = SystemTestApplication.class)
@ActiveProfiles("test")
@ContextConfiguration(initializers = SystemContainerContextInitializer.class)
@Transactional
class CustomerDescendantServiceIT {
    @Autowired
    private CustomerDescendantService customerDescendantService;
    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void traversesEveryBranchWithRelativeDepthStablePagesAndUnfilteredDetails() {
        customer(800001, null);
        customer(800003, 800001L);
        customer(800002, 800001L);
        customer(800004, 800003L);
        customer(800005, 800002L);
        customer(800006, 800004L);
        customer(800007, 800006L);
        customer(800008, 800007L);
        customer(800009, null);
        customer(800010, 800009L);
        customer(800011, 800001L);
        jdbc.update("UPDATE nv_customer SET del=1 WHERE id=800011");
        jdbc.update("""
                UPDATE nv_customer
                   SET real_customer=0, status=0,
                       balance=12345678901234567.123456,
                       compute_wallet_balance=23456789012345678.234567,
                       compute_earning_total=34567890123456789.345678,
                       active_time='2026-10-02 13:14:15.234567',
                       deposit_total=123.45, withdraw_total=67.89,
                       create_time='2026-10-01 12:13:14.123456'
                 WHERE id=800007
                """);

        List<CustomerDescendantVo> all = new ArrayList<>();
        for (long current = 1; current <= 4; current++) {
            PageResult<CustomerDescendantVo> page = page(800001L, current, 2);
            assertThat(page.getTotalCount()).isEqualTo(7);
            assertThat(page.getTotalPage()).isEqualTo(4);
            all.addAll(page.getList());
        }
        assertThat(all).extracting(CustomerDescendantVo::getId, CustomerDescendantVo::getDepth)
                .containsExactly(tuple(800002L, 1), tuple(800003L, 1),
                        tuple(800004L, 2), tuple(800005L, 2), tuple(800006L, 3),
                        tuple(800007L, 4), tuple(800008L, 5));
        assertThat(page(800001L, 3, 2).getList()).last().satisfies(row -> {
            assertThat(row.getId()).isEqualTo(800007L);
            assertThat(row.getDepth()).isEqualTo(4);
            assertThat(row.getDialCode()).isEqualTo("234");
            assertThat(row.getPhone()).isEqualTo("800007");
            assertThat(row.getReferrerDialCode()).isEqualTo("234");
            assertThat(row.getReferrerPhone()).isEqualTo("800006");
            assertThat(row.getRealCustomer()).isFalse();
            assertThat(row.getBalance()).isEqualByComparingTo("12345678901234567.123456");
            assertThat(row.getComputeWalletBalance()).isEqualByComparingTo("23456789012345678.234567");
            assertThat(row.getComputeEarningTotal()).isEqualByComparingTo("34567890123456789.345678");
            assertThat(row.getActiveTime()).isEqualTo(Instant.parse("2026-10-02T13:14:15.234567Z"));
            assertThat(row.getDepositTotal()).isEqualByComparingTo("123.45");
            assertThat(row.getWithdrawTotal()).isEqualByComparingTo("67.89");
            assertThat(row.getRegistrationTime()).isEqualTo(Instant.parse("2026-10-01T12:13:14.123456Z"));
        });
        assertThat(all).first().satisfies(row -> {
            assertThat(row.getBalance()).isEqualByComparingTo("0");
            assertThat(row.getComputeWalletBalance()).isEqualByComparingTo("0");
            assertThat(row.getComputeEarningTotal()).isEqualByComparingTo("0");
            assertThat(row.getActiveTime()).isNull();
        });
        assertThat(page(800003L, 1, 20).getList())
                .extracting(CustomerDescendantVo::getId, CustomerDescendantVo::getDepth)
                .containsExactly(tuple(800004L, 1), tuple(800006L, 2),
                        tuple(800007L, 3), tuple(800008L, 4));
        assertThat(page(800001L, Long.MAX_VALUE, 200).getList()).isEmpty();
        assertThat(page(800008L, 1, 20).getList()).isEmpty();
        assertThat(page(800008L, 1, 20).getTotalCount()).isZero();
    }

    @Test
    void traversesBeyondTheDatabaseRecursiveQueryDefaultDepth() {
        customer(810000, null);
        List<Object[]> chain = new ArrayList<>();
        for (long id = 810001; id <= 811005; id++) {
            chain.add(customerValues(id, id - 1));
        }
        jdbc.batchUpdate(INSERT_CUSTOMER, chain);
        PageResult<CustomerDescendantVo> last = page(810000L, 6, 200);
        assertThat(last.getTotalCount()).isEqualTo(1005);
        assertThat(last.getList()).hasSize(5);
        assertThat(last.getList()).last().satisfies(row -> {
            assertThat(row.getId()).isEqualTo(811005L);
            assertThat(row.getDepth()).isEqualTo(1005);
        });
    }

    @Test
    void sortsTheCompleteLayerAcrossParentBatchesBeforeSelectingThePage() {
        customer(820000, null);
        List<Object[]> wide = new ArrayList<>();
        for (long id = 820001; id <= 821001; id++) {
            wide.add(customerValues(id, 820000L));
        }
        wide.add(customerValues(830001, 820001L));
        wide.add(customerValues(830000, 821001L));
        jdbc.batchUpdate(INSERT_CUSTOMER, wide);
        PageResult<CustomerDescendantVo> boundary = page(820000L, 501, 2);
        assertThat(boundary.getTotalCount()).isEqualTo(1003);
        assertThat(boundary.getList())
                .extracting(CustomerDescendantVo::getId, CustomerDescendantVo::getDepth)
                .containsExactly(tuple(821001L, 1), tuple(830000L, 2));
        assertThat(page(820000L, 502, 2).getList())
                .extracting(CustomerDescendantVo::getId).containsExactly(830001L);
    }

    @Test
    void requiresAnExistingSelectedCustomer() {
        assertThatThrownBy(() -> page(null, 1, 20))
                .isInstanceOf(InvalidArgumentException.class);
        assertThatThrownBy(() -> page(899999L, 1, 20))
                .isInstanceOf(IllegalConditionException.class);
    }

    private PageResult<CustomerDescendantVo> page(Long root, long current, long size) {
        CustomerDescendantPageDto query = new CustomerDescendantPageDto();
        query.setCustomerId(root);
        query.setCurrentPage(current);
        query.setPageSize(size);
        return customerDescendantService.getPage(query);
    }

    private static final String INSERT_CUSTOMER = """
            INSERT INTO nv_customer
                (id,user_id,dial_code,phone,password,nickname,invitation_code,
                 referrer_id,reg_ip,create_time)
            VALUES (?,?,'234',?,'hash',?,?,?,'127.0.0.1',UTC_TIMESTAMP(6))
            """;

    private void customer(long id, Long referrerId) {
        jdbc.update(INSERT_CUSTOMER, customerValues(id, referrerId));
    }

    private Object[] customerValues(long id, Long referrerId) {
        String value = Long.toString(id);
        return new Object[] {id, id, value, value, value, referrerId};
    }
}
