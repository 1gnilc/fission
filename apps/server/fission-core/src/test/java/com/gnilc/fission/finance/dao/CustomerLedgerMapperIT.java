package com.gnilc.fission.finance.dao;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gnilc.fission.customer.dao.CustomerDao;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.finance.entity.dto.AdminLedgerPageDto;
import com.gnilc.fission.finance.entity.enums.LedgerDirection;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import com.gnilc.fission.finance.entity.vo.AdminLedgerVo;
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

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = SystemTestApplication.class)
@ActiveProfiles("test")
@ContextConfiguration(initializers = SystemContainerContextInitializer.class)
@Transactional
class CustomerLedgerMapperIT {
    @Autowired private CustomerDao customerDao;
    @Autowired private CustomerLedgerDao customerLedgerDao;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void adminQueryFiltersExactReferenceAndOrdersNewestFirst() {
        CustomerBo customer = insertCustomer();
        insertLedger(customer, "MAPPER-LEDGER-OLD", "2026-08-14 12:00:00", "10.00");
        insertLedger(customer, "MAPPER-LEDGER-NEW", "2026-08-14 12:00:01", "20.00");

        AdminLedgerPageDto query = new AdminLedgerPageDto();
        query.setDialCode("234");
        query.setPhone(customer.getPhone());
        query.setDirection(LedgerDirection.INCOME);
        query.setType(LedgerType.DEPOSIT);
        query.setAmountMin(new BigDecimal("10.00"));
        query.setAmountMax(new BigDecimal("20.00"));
        query.setCreatedFrom(Instant.parse("2026-08-14T12:00:00Z"));
        query.setCreatedTo(Instant.parse("2026-08-14T12:00:01Z"));

        IPage<AdminLedgerVo> page = customerLedgerDao.selectAdminPage(Page.of(1, 20), query);

        assertThat(page.getRecords()).extracting(AdminLedgerVo::getRef)
                .containsExactly("MAPPER-LEDGER-NEW", "MAPPER-LEDGER-OLD");
        query.setRef("MAPPER-LEDGER-OLD");
        assertThat(customerLedgerDao.selectAdminPage(Page.of(1, 20), query).getRecords())
                .singleElement()
                .extracting(AdminLedgerVo::getAmount)
                .isEqualTo(new BigDecimal("10.000000"));
    }

    private CustomerBo insertCustomer() {
        CustomerBo customer = new CustomerBo();
        customer.setUserId(951_003L);
        customer.setDialCode("234");
        customer.setPhone("8051000003");
        customer.setPassword("hash");
        customer.setNickname("Mapper Customer");
        customer.setStatus(true);
        customer.setInvitationCode("510003");
        customer.setRegIp("127.0.0.1");
        assertThat(customerDao.insert(customer)).isEqualTo(1);
        return customer;
    }

    private void insertLedger(
            CustomerBo customer,
            String ref,
            String created,
            String amount) {
        jdbc.update("""
                INSERT INTO nv_customer_ledger (
                    create_time, customer_id, amount, direction, type, ref,
                    balance_before, balance_after, remark
                ) VALUES (?, ?, ?, 'INCOME', 'DEPOSIT', ?, 0.00, ?, 'Mapper row')
                """, created, customer.getId(), amount, ref, amount);
    }
}
