package com.gnilc.fission.finance.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.customer.service.CustomerContextService;
import com.gnilc.fission.finance.dao.CustomerLedgerDao;
import com.gnilc.fission.finance.entity.dto.AdminLedgerPageDto;
import com.gnilc.fission.finance.entity.enums.LedgerDirection;
import com.gnilc.fission.finance.entity.enums.LedgerType;
import com.gnilc.fission.finance.entity.vo.AdminLedgerVo;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CustomerLedgerQueryServiceTest {
    private final CustomerLedgerDao ledgerDao = mock(CustomerLedgerDao.class);
    private final CustomerContextService customerContext = mock(CustomerContextService.class);
    private final I18nMessageService i18nMessageService = mock(I18nMessageService.class);
    private final CustomerLedgerQueryService customerLedgerQueryService = new CustomerLedgerQueryService(
            ledgerDao, customerContext, i18nMessageService);

    @Test
    void adminPageUsesTheRequestedPageAndReturnsMapperRows() {
        AdminLedgerPageDto request = new AdminLedgerPageDto();
        request.setCurrentPage(2L);
        request.setPageSize(20L);
        AdminLedgerVo row = new AdminLedgerVo();
        row.setId(9L);
        Page<AdminLedgerVo> page = Page.of(2, 20, 21);
        page.setRecords(List.of(row));
        when(ledgerDao.selectAdminPage(any(), any())).thenReturn(page);

        PageResult<AdminLedgerVo> result = customerLedgerQueryService.getAdminPage(request);

        assertThat(result.getList()).containsExactly(row);
        assertThat(result.getCurrentPage()).isEqualTo(2);
        assertThat(result.getTotalCount()).isEqualTo(21);
        verify(ledgerDao).selectAdminPage(
                org.mockito.ArgumentMatchers.argThat(requested ->
                        requested.getCurrent() == 2 && requested.getSize() == 20),
                org.mockito.ArgumentMatchers.same(request));
    }

    @Test
    void adminPageRejectsDirectionAndTypeMismatchBeforeQueryingTheMapper() {
        AdminLedgerPageDto request = new AdminLedgerPageDto();
        request.setDirection(LedgerDirection.EXPENSE);
        request.setType(LedgerType.DEPOSIT);
        when(i18nMessageService.get("system.ledger.direction.type.invalid"))
                .thenReturn("direction mismatch");

        assertThatThrownBy(() -> customerLedgerQueryService.getAdminPage(request))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("direction mismatch");

        verify(ledgerDao, never()).selectAdminPage(any(), any());
    }

    @Test
    void adminPageRejectsAnAmountRangeWhoseMinimumExceedsItsMaximum() {
        AdminLedgerPageDto request = new AdminLedgerPageDto();
        request.setAmountMin(new BigDecimal("20.00"));
        request.setAmountMax(new BigDecimal("10.00"));
        when(i18nMessageService.get("system.ledger.amount.range.invalid"))
                .thenReturn("amount range invalid");

        assertThatThrownBy(() -> customerLedgerQueryService.getAdminPage(request))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("amount range invalid");

        verify(ledgerDao, never()).selectAdminPage(any(), any());
    }

    @Test
    void adminPageRejectsATimeRangeWhoseStartIsAfterItsEnd() {
        AdminLedgerPageDto request = new AdminLedgerPageDto();
        request.setCreatedFrom(Instant.parse("2026-08-14T12:00:01Z"));
        request.setCreatedTo(Instant.parse("2026-08-14T12:00:00Z"));
        when(i18nMessageService.get("system.ledger.time.range.invalid"))
                .thenReturn("time range invalid");

        assertThatThrownBy(() -> customerLedgerQueryService.getAdminPage(request))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("time range invalid");

        verify(ledgerDao, never()).selectAdminPage(any(), any());
    }
}
