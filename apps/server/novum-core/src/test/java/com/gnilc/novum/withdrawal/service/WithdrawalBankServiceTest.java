package com.gnilc.novum.withdrawal.service;

import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.novum.withdrawal.dao.WithdrawalAccountDao;
import com.gnilc.novum.withdrawal.entity.bo.WithdrawalBankBo;
import com.gnilc.novum.withdrawal.entity.dto.WithdrawalBankDto;
import com.gnilc.novum.withdrawal.service.impl.WithdrawalBankServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WithdrawalBankServiceTest {
    private final WithdrawalAccountDao accounts = mock(WithdrawalAccountDao.class);
    private WithdrawalBankServiceImpl banks;

    @BeforeEach
    void setUp() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        banks = spy(new WithdrawalBankServiceImpl(
                accounts, new I18nMessageService(source, "en-US")));
    }

    @Test
    void createPersistsCanonicalBankDataUnchanged() {
        doAnswer(invocation -> {
            WithdrawalBankBo bank = invocation.getArgument(0);
            bank.setId(9L);
            return true;
        }).when(banks).save(any(WithdrawalBankBo.class));

        Long id = banks.create(bank("First Bank", "opaque-044", true));

        assertThat(id).isEqualTo(9L);
        verify(banks).save(org.mockito.ArgumentMatchers.argThat(saved ->
                saved.getName().equals("First Bank")
                        && saved.getCode().equals("opaque-044")
                        && Boolean.TRUE.equals(saved.getStatus())));
    }

    @Test
    void createRejectsNonCanonicalNameInsteadOfNormalizingIt() {
        assertThatThrownBy(() -> banks.create(bank(" First  Bank ", "044", true)))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Withdrawal Bank information is invalid.");

        verify(banks, never()).save(any());
    }

    @Test
    void removeRejectsAReferencedBank() {
        WithdrawalBankBo bank = new WithdrawalBankBo();
        bank.setId(9L);
        bank.setCode("044");
        doReturn(bank).when(banks).getById(9L);
        when(accounts.countByBankCode("044")).thenReturn(1L);

        assertThatThrownBy(() -> banks.remove(9L))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("Withdrawal Bank is referenced by an account.");

        verify(banks, never()).removeById(9L);
    }

    private WithdrawalBankDto bank(String name, String code, Boolean status) {
        WithdrawalBankDto dto = new WithdrawalBankDto();
        dto.setName(name);
        dto.setCode(code);
        dto.setStatus(status);
        return dto;
    }
}
