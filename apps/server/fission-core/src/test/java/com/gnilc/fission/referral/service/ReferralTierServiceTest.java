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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 验证固定档位整组更新、严格递增规则，以及手工设档与自动补足不同的行为。 */
class ReferralTierServiceTest {
    @Test
    void updatesOnlyTheFixedStrictlyIncreasingManagedTierGroup() {
        ReferralTierDao dao = mock(ReferralTierDao.class);
        CustomerService customers = mock(CustomerService.class);
        ReferralTierService service = new ReferralTierServiceImpl(
                dao, customers, mock(I18nMessageService.class));
        List<ReferralTierBo> current = List.of(
                tier(1L, "GOLD", 3, "13.00", 1),
                tier(2L, "PLATINUM", 10, "16.00", 2),
                tier(3L, "DIAMOND", 20, "20.00", 3));
        when(dao.selectManagedForUpdate()).thenReturn(current);
        when(dao.updateById(org.mockito.ArgumentMatchers.any(ReferralTierBo.class)))
                .thenReturn(1);

        service.updateGroup(group(
                item("GOLD", 4, "14"),
                item("PLATINUM", 12, "17.0"),
                item("DIAMOND", 25, "21.00")));

        verify(dao).updateById(org.mockito.ArgumentMatchers.argThat(
                (ReferralTierBo value) ->
                value.getTier().equals("GOLD")
                        && value.getThreshold() == 4
                        && value.getRate().compareTo(new BigDecimal("14.00")) == 0));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidGroups")
    void invalidGroupIdentifiesTheRuleAndWritesNothing(
            String scenario,
            ReferralTierGroupDto group,
            String message) {
        ReferralTierDao dao = mock(ReferralTierDao.class);
        ReferralTierService service = new ReferralTierServiceImpl(
                dao, mock(CustomerService.class), messages());

        assertThatThrownBy(() -> service.updateGroup(group))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage(message);

        verify(dao, never()).selectManagedForUpdate();
        verify(dao, never()).updateById(
                org.mockito.ArgumentMatchers.any(ReferralTierBo.class));
    }

    @Test
    void adminEnablesAutomaticTierAndAppliesTheHighestCurrentQualification() {
        ReferralTierDao dao = mock(ReferralTierDao.class);
        CustomerService customers = mock(CustomerService.class);
        ReferralTierService service = new ReferralTierServiceImpl(
                dao, customers, mock(I18nMessageService.class));
        CustomerBo customer = new CustomerBo();
        customer.setId(7L);
        customer.setQualifiedCount(12L);
        customer.setReferralTier(TeamCustomerConstant.REFERRAL_TIER_REGULAR);
        customer.setAutoTier(false);
        when(customers.getCustomer(7L, true)).thenReturn(customer);
        when(dao.selectManaged()).thenReturn(List.of(
                tier(1L, "GOLD", 3, "13.00", 1),
                tier(2L, "PLATINUM", 10, "16.00", 2),
                tier(3L, "DIAMOND", 20, "20.00", 3)));
        when(customers.updateById(customer)).thenReturn(true);

        service.enableAutomaticTier(7L);

        assertThat(customer.getAutoTier()).isTrue();
        assertThat(customer.getReferralTier()).isEqualTo("PLATINUM");
        verify(customers).updateById(customer);
    }

    private static Stream<Arguments> invalidGroups() {
        return Stream.of(
                Arguments.of(
                        "missing item",
                        group(Arrays.asList(
                                null,
                                item("PLATINUM", 10, "16.00"),
                                item("DIAMOND", 20, "20.00"))),
                        "Referral Tier item 1 is required."),
                Arguments.of(
                        "fixed order mismatch",
                        group(
                                item("PLATINUM", 3, "13.00"),
                                item("GOLD", 10, "16.00"),
                                item("DIAMOND", 20, "20.00")),
                        "Referral Tier item 1 must be GOLD."),
                Arguments.of(
                        "missing Threshold",
                        group(
                                item("GOLD", null, "13.00"),
                                item("PLATINUM", 10, "16.00"),
                                item("DIAMOND", 20, "20.00")),
                        "Referral Tier item 1 Threshold is required."),
                Arguments.of(
                        "non-positive Threshold",
                        group(
                                item("GOLD", 0, "13.00"),
                                item("PLATINUM", 10, "16.00"),
                                item("DIAMOND", 20, "20.00")),
                        "Referral Tier item 1 Threshold must be greater than zero."),
                Arguments.of(
                        "non-increasing Threshold",
                        group(
                                item("GOLD", 10, "13.00"),
                                item("PLATINUM", 10, "16.00"),
                                item("DIAMOND", 20, "20.00")),
                        "Referral Tier item 2 Threshold must exceed the previous tier."),
                Arguments.of(
                        "missing Rate",
                        group(
                                item("GOLD", 3, null),
                                item("PLATINUM", 10, "16.00"),
                                item("DIAMOND", 20, "20.00")),
                        "Referral Tier item 1 Rate is required."),
                Arguments.of(
                        "Rate has more than two decimal places",
                        group(
                                item("GOLD", 3, "13.001"),
                                item("PLATINUM", 10, "16.00"),
                                item("DIAMOND", 20, "20.00")),
                        "Referral Tier item 1 Rate must have at most two decimal places."),
                Arguments.of(
                        "non-increasing Rate",
                        group(
                                item("GOLD", 3, "13.00"),
                                item("PLATINUM", 10, "13.00"),
                                item("DIAMOND", 20, "20.00")),
                        "Referral Tier item 2 Rate must exceed the previous tier."),
                Arguments.of(
                        "Rate reaches one hundred",
                        group(
                                item("GOLD", 3, "13.00"),
                                item("PLATINUM", 10, "16.00"),
                                item("DIAMOND", 20, "100.00")),
                        "Referral Tier item 3 Rate must be below 100.00."));
    }

    private static I18nMessageService messages() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        return new I18nMessageService(source, "en-US");
    }

    private static ReferralTierGroupDto group(
            ReferralTierItemDto... items) {
        return group(List.of(items));
    }

    private static ReferralTierGroupDto group(List<ReferralTierItemDto> items) {
        ReferralTierGroupDto result = new ReferralTierGroupDto();
        result.setTiers(items);
        return result;
    }

    private static ReferralTierItemDto item(
            String tier,
            Integer threshold,
            String rate) {
        ReferralTierItemDto result = new ReferralTierItemDto();
        result.setTier(tier);
        result.setThreshold(threshold);
        result.setRate(rate == null ? null : new BigDecimal(rate));
        return result;
    }

    private ReferralTierBo tier(
            long id, String tier, int threshold, String rate, int sortOrder) {
        ReferralTierBo result = new ReferralTierBo();
        result.setId(id);
        result.setTier(tier);
        result.setThreshold(threshold);
        result.setRate(new BigDecimal(rate));
        result.setSortOrder(sortOrder);
        return result;
    }
}
