package com.gnilc.novum.withdrawal.service;

import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.novum.customer.entity.bo.CustomerBo;
import com.gnilc.novum.customer.service.CustomerService;
import com.gnilc.novum.finance.entity.bo.CustomerLedgerBo;
import com.gnilc.novum.finance.entity.enums.LedgerType;
import com.gnilc.novum.finance.service.CustomerLedgerService;
import com.gnilc.novum.withdrawal.dao.WithdrawalDao;
import com.gnilc.novum.withdrawal.entity.bo.WithdrawalBo;
import com.gnilc.novum.withdrawal.entity.dto.WithdrawalRejectionDto;
import com.gnilc.novum.withdrawal.entity.dto.AdminWithdrawalPageDto;
import com.gnilc.novum.withdrawal.entity.enums.WithdrawalStatus;
import com.gnilc.novum.withdrawal.entity.vo.AdminWithdrawalDetailVo;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.mockito.ArgumentMatchers.any;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WithdrawalAdministrationServiceTest {
    @Test
    void adminQueryRequiresACompletePhoneIdentityAndReturnsReadOnlyDetail() {
        WithdrawalDao dao = mock(WithdrawalDao.class);
        WithdrawalAdministrationService service = service(dao);
        AdminWithdrawalPageDto incompletePhone = new AdminWithdrawalPageDto();
        incompletePhone.setDialCode("234");

        assertThatThrownBy(() -> service.getPage(incompletePhone))
                .isInstanceOf(com.gnilc.common.exception.InvalidArgumentException.class);

        AdminWithdrawalPageDto query = new AdminWithdrawalPageDto();
        query.setDialCode("234");
        query.setPhone("8012345678");
        when(dao.selectAdminPage(any(), org.mockito.ArgumentMatchers.same(query)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        assertThat(service.getPage(query).getList()).isEmpty();

        AdminWithdrawalDetailVo detail = new AdminWithdrawalDetailVo();
        detail.setId(17L);
        detail.setAdminRemark("verified");
        when(dao.selectAdminDetail(17L)).thenReturn(detail);
        assertThat(service.getDetail(17L).getAdminRemark()).isEqualTo("verified");
    }

    @Test
    void rejectionRestoresTheFullHoldAndAppendsReleaseLedger() {
        WithdrawalDao dao = mock(WithdrawalDao.class);
        CustomerService customers = mock(CustomerService.class);
        CustomerLedgerService ledger = mock(CustomerLedgerService.class);
        WithdrawalAdministrationService service = new WithdrawalAdministrationService(
                dao,
                customers,
                ledger,
                Clock.fixed(Instant.parse("2026-08-14T05:00:00Z"), ZoneOffset.UTC),
                mock(I18nMessageService.class));
        WithdrawalBo withdrawal = new WithdrawalBo();
        withdrawal.setId(17L);
        withdrawal.setCustomerId(41L);
        withdrawal.setAmount(new BigDecimal("1000.00"));
        withdrawal.setStatus(WithdrawalStatus.PENDING);
        when(dao.selectByIdForUpdate(17L)).thenReturn(withdrawal);
        CustomerBo customer = new CustomerBo();
        customer.setId(41L);
        customer.setBalance(new BigDecimal("4000.00"));
        when(customers.getCustomer(41L, true)).thenReturn(customer);
        when(customers.increaseBalance(41L, new BigDecimal("1000.00"))).thenReturn(true);
        when(ledger.append(any())).thenReturn(true);
        when(dao.transitionStatus(
                17L,
                WithdrawalStatus.PENDING,
                WithdrawalStatus.REJECTED,
                Instant.parse("2026-08-14T05:00:00Z"),
                null,
                "Account verification failed"))
                .thenReturn(1);
        WithdrawalRejectionDto request = new WithdrawalRejectionDto();
        request.setReason("Account verification failed");

        service.reject(17L, request);

        verify(ledger).append(org.mockito.ArgumentMatchers.argThat(entry ->
                entry.getType() == LedgerType.WITHDRAWAL_RELEASE
                        && entry.getAmount().compareTo(new BigDecimal("1000.00")) == 0
                        && entry.getBalanceBefore().compareTo(new BigDecimal("4000.00")) == 0
                        && entry.getBalanceAfter().compareTo(new BigDecimal("5000.00")) == 0));
    }

    @Test
    void rejectionRejectsBoundaryWhitespaceInsteadOfTrimmingTheReason() {
        WithdrawalDao dao = mock(WithdrawalDao.class);
        WithdrawalAdministrationService service = service(dao);
        WithdrawalRejectionDto request = new WithdrawalRejectionDto();
        request.setReason(" Account verification failed ");

        assertThatThrownBy(() -> service.reject(17L, request))
                .isInstanceOf(com.gnilc.common.exception.InvalidArgumentException.class);
    }

    private WithdrawalAdministrationService service(WithdrawalDao dao) {
        return new WithdrawalAdministrationService(
                dao,
                mock(CustomerService.class),
                mock(CustomerLedgerService.class),
                Clock.fixed(Instant.parse("2026-08-14T05:00:00Z"), ZoneOffset.UTC),
                mock(I18nMessageService.class));
    }
}
