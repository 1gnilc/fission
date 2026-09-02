package com.gnilc.fission.referral.service;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.customer.constant.TeamCustomerConstant;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.service.CustomerService;
import com.gnilc.fission.referral.dao.ReferralTierDao;
import com.gnilc.fission.referral.entity.bo.ReferralTierBo;
import com.gnilc.fission.referral.entity.dto.ReferralTierGroupDto;
import com.gnilc.fission.referral.entity.dto.ReferralTierItemDto;
import com.gnilc.fission.referral.service.impl.ReferralTierServiceImpl;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ReferralTierServiceTest {
    @Test
    void updatesOnlyTheFixedStrictlyIncreasingManagedTierGroup() {
        ReferralTierDao dao = mock(ReferralTierDao.class);
        CustomerService customerService = mock(CustomerService.class);
        ReferralTierService service = new ReferralTierServiceImpl(
                dao, customerService, mock(I18nMessageService.class));
        List<ReferralTierBo> current = List.of(
                tier(1L, "GOLD", 3L, "13.00", 1),
                tier(2L, "PLATINUM", 10L, "16.00", 2),
                tier(3L, "DIAMOND", 20L, "20.00", 3));
        when(dao.selectManagedForUpdate()).thenReturn(current);
        when(dao.updateById(org.mockito.ArgumentMatchers.any(ReferralTierBo.class)))
                .thenReturn(1);

        service.updateGroup(group(
                item("GOLD", 4L, "14.00"),
                item("PLATINUM", 12L, "17.00"),
                item("DIAMOND", 25L, "21.00")));

        verify(dao).updateById(org.mockito.ArgumentMatchers.argThat(
                (ReferralTierBo value) ->
                value.getTier().equals("GOLD")
                        && value.getThreshold() == 4L
                        && value.getRate().compareTo(new BigDecimal("14.00")) == 0));
    }

    @Test
    void invalidGroupWritesNothing() {
        ReferralTierDao dao = mock(ReferralTierDao.class);
        ReferralTierService service = new ReferralTierServiceImpl(
                dao, mock(CustomerService.class), mock(I18nMessageService.class));

        assertThatThrownBy(() -> service.updateGroup(group(
                item("GOLD", 10L, "13.00"),
                item("PLATINUM", 10L, "16.00"),
                item("DIAMOND", 20L, "20.00"))))
                .isInstanceOf(InvalidArgumentException.class);

        verify(dao, never()).selectManagedForUpdate();
        verify(dao, never()).updateById(
                org.mockito.ArgumentMatchers.any(ReferralTierBo.class));
    }

    @Test
    void adminEnablesAutomaticTierAndAppliesTheHighestCurrentQualification() {
        ReferralTierDao dao = mock(ReferralTierDao.class);
        CustomerService customerService = mock(CustomerService.class);
        ReferralTierService service = new ReferralTierServiceImpl(
                dao, customerService, mock(I18nMessageService.class));
        CustomerBo customer = new CustomerBo();
        customer.setId(7L);
        customer.setQualifiedCount(12L);
        customer.setReferralTier(TeamCustomerConstant.REFERRAL_TIER_REGULAR);
        customer.setAutoTier(false);
        when(customerService.getCustomer(7L, true)).thenReturn(customer);
        when(dao.selectManaged()).thenReturn(List.of(
                tier(1L, "GOLD", 3L, "13.00", 1),
                tier(2L, "PLATINUM", 10L, "16.00", 2),
                tier(3L, "DIAMOND", 20L, "20.00", 3)));
        when(customerService.updateById(customer)).thenReturn(true);

        service.enableAutomaticTier(7L);

        assertThat(customer.getAutoTier()).isTrue();
        assertThat(customer.getReferralTier()).isEqualTo("PLATINUM");
        verify(customerService).updateById(customer);
    }

    private ReferralTierGroupDto group(ReferralTierItemDto... items) {
        ReferralTierGroupDto result = new ReferralTierGroupDto();
        result.setTiers(List.of(items));
        return result;
    }

    private ReferralTierItemDto item(String tier, long threshold, String rate) {
        ReferralTierItemDto result = new ReferralTierItemDto();
        result.setTier(tier);
        result.setThreshold(threshold);
        result.setRate(rate);
        return result;
    }

    private ReferralTierBo tier(
            long id, String tier, long threshold, String rate, int sortOrder) {
        ReferralTierBo result = new ReferralTierBo();
        result.setId(id);
        result.setTier(tier);
        result.setThreshold(threshold);
        result.setRate(new BigDecimal(rate));
        result.setSortOrder(sortOrder);
        return result;
    }
}
