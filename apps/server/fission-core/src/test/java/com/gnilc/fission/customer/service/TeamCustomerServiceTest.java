package com.gnilc.fission.customer.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.exception.UnknownErrorException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.fission.customer.dao.CustomerDirectRegistrationCount;
import com.gnilc.fission.customer.dao.TeamCustomerDao;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.entity.dto.CustomerTeamPageDto;
import com.gnilc.fission.customer.entity.dto.TeamCustomerPageDto;
import com.gnilc.fission.customer.entity.dto.TeamOverviewQueryDto;
import com.gnilc.fission.customer.entity.vo.CustomerTeamInfoVo;
import com.gnilc.fission.customer.entity.vo.CustomerTeamVo;
import com.gnilc.fission.customer.entity.vo.TeamCustomerVo;
import com.gnilc.fission.customer.entity.vo.TeamOverviewVo;
import com.gnilc.fission.customer.service.impl.TeamCustomerServiceImpl;
import com.gnilc.fission.referral.dao.ReferralTierDao;
import com.gnilc.fission.referral.entity.bo.ReferralTierBo;
import com.gnilc.fission.setting.service.ReferralLevelRates;
import com.gnilc.fission.setting.service.SettingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doReturn;

/** Team Customer 业务查询测试。 */
class TeamCustomerServiceTest {
    private static final Clock CLOCK = Clock.fixed(
            Instant.parse("2026-08-14T00:30:00Z"), ZoneOffset.UTC);
    private final TeamCustomerDao teamCustomerDao = mock(TeamCustomerDao.class);
    private final CustomerContextService customerContextService = mock(CustomerContextService.class);
    private final ReferralTierDao referralTierDao = mock(ReferralTierDao.class);
    private final SettingService settingService = mock(SettingService.class);
    private TeamCustomerServiceImpl teamCustomerService;

    /** 创建使用英文消息的 Team Customer 服务。 */
    @BeforeEach
    void setUp() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        teamCustomerService = spy(new TeamCustomerServiceImpl(
                teamCustomerDao,
                customerContextService,
                referralTierDao,
                settingService,
                new I18nMessageService(source, "en-US"),
                CLOCK));
    }

    /** Team Overview 使用当前 Customer，并以 UTC Instant 日界线查询持久化聚合计数。 */
    @Test
    void getTeamOverviewUsesCurrentCustomerAndUtcInstantDayBoundaries() {
        CustomerBo customer = customer();
        TeamOverviewVo queriedOverview = new TeamOverviewVo();
        queriedOverview.setDirectRegistrationCount(2L);
        queriedOverview.setQualifiedDirectReferralCount(1L);
        queriedOverview.setTotalTeamSize(4L);
        queriedOverview.setLevel1Count(2L);
        queriedOverview.setLevel2Count(1L);
        queriedOverview.setLevel3Count(1L);
        queriedOverview.setEverDepositedCustomerCount(3L);
        queriedOverview.setTodayTeamSize(2L);
        queriedOverview.setTodayNewEverDepositedCustomerCount(1L);
        queriedOverview.setLevel1TotalEarned(new BigDecimal("3400.00"));
        queriedOverview.setLevel2TotalEarned(new BigDecimal("620.00"));
        queriedOverview.setLevel3TotalEarned(new BigDecimal("180.00"));
        when(customerContextService.requireCurrentCustomer()).thenReturn(customer);
        when(teamCustomerDao.selectOverview(
                41L,
                Instant.parse("2026-08-13T16:00:00Z"),
                Instant.parse("2026-08-14T16:00:00Z"))).thenReturn(queriedOverview);
        when(referralTierDao.selectManaged()).thenReturn(List.of(
                tier("GOLD", 3, "13.00", 1),
                tier("PLATINUM", 10, "16.00", 2),
                tier("DIAMOND", 20, "20.00", 3)));
        when(settingService.getReferralLevelRates()).thenReturn(
                new ReferralLevelRates(
                        new BigDecimal("10.00"),
                        new BigDecimal("2.00"),
                        new BigDecimal("1.00")));

        TeamOverviewQueryDto dto = new TeamOverviewQueryDto();
        dto.setTimezoneOffsetMinutes(480);
        TeamOverviewVo overview = teamCustomerService.getTeamOverview(dto);

        assertThat(overview.getDirectRegistrationCount()).isEqualTo(2L);
        assertThat(overview.getQualifiedDirectReferralCount()).isEqualTo(1L);
        assertThat(overview.getTotalTeamSize()).isEqualTo(4L);
        assertThat(overview.getEverDepositedCustomerCount()).isEqualTo(3L);
        assertThat(overview.getTodayTeamSize()).isEqualTo(2L);
        assertThat(overview.getTodayNewEverDepositedCustomerCount()).isEqualTo(1L);
        assertThat(overview.getInvitationCode()).isEqualTo("123456");
        assertThat(overview.getCurrentTierRate())
                .isEqualByComparingTo(new BigDecimal("13.00"));
        assertThat(overview.getNextTier()).isEqualTo("PLATINUM");
        assertThat(overview.getNextTierThreshold()).isEqualTo(10);
        assertThat(overview.getNextTierRemaining()).isEqualTo(9L);
        assertThat(overview.getLevel1CommissionRate()).isEqualTo("10.00");
        assertThat(overview.getLevel2CommissionRate()).isEqualTo("2.00");
        assertThat(overview.getLevel3CommissionRate()).isEqualTo("1.00");
        assertThat(overview.getLevel1TotalEarned())
                .isEqualByComparingTo("3400.00");
        assertThat(overview.getLevel2TotalEarned())
                .isEqualByComparingTo("620.00");
        assertThat(overview.getLevel3TotalEarned())
                .isEqualByComparingTo("180.00");
        verify(teamCustomerDao).selectOverview(
                41L,
                Instant.parse("2026-08-13T16:00:00Z"),
                Instant.parse("2026-08-14T16:00:00Z"));
    }

    /** Team Overview 拒绝缺失或超出真实时区范围的偏移。 */
    @Test
    void getTeamOverviewRejectsInvalidTimezoneOffsetBeforeReadingCustomer() {
        for (Integer offset : new Integer[]{null, -721, 841}) {
            TeamOverviewQueryDto dto = new TeamOverviewQueryDto();
            dto.setTimezoneOffsetMinutes(offset);

            assertThatThrownBy(() -> teamCustomerService.getTeamOverview(dto))
                    .isInstanceOf(InvalidArgumentException.class)
                    .hasMessage("Timezone offset must be between -720 and 840 minutes.");
        }

        verify(customerContextService, never()).requireCurrentCustomer();
        verify(teamCustomerDao, never()).selectOverview(any(), any(), any());
    }

    @Test
    void teamQueryDistinguishesMissingQueryInformation() {
        assertThatThrownBy(() -> teamCustomerService.getTeamOverview(null))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Team query information is required.");

        verify(customerContextService, never()).requireCurrentCustomer();
        verify(teamCustomerDao, never()).selectOverview(any(), any(), any());
    }

    /** Team Customer 分页在输出边界完成隐私脱敏。 */
    @Test
    void getTeamCustomerPageMasksPrivateFieldsAndOmitsNonL1Qualification() {
        CustomerBo customer = customer();
        TeamCustomerVo row = new TeamCustomerVo();
        row.setAvatarObjectKey("images/customer.webp");
        row.setNickname("😀Alpha");
        row.setDialCode("234");
        row.setPhone("8051234582");
        row.setRegistrationTime(Instant.parse("2026-08-01T12:00:00Z"));
        row.setDepositTotal(new BigDecimal("123.45"));
        row.setWithdrawTotal(new BigDecimal("67.89"));
        row.setQualified(true);
        Page<TeamCustomerVo> page = new Page<>(2, 20, 1);
        page.setRecords(List.of(row));
        when(customerContextService.requireCurrentCustomer()).thenReturn(customer);
        when(teamCustomerDao.getTeamCustomerPage(any(), any(), any())).thenReturn(page);
        TeamCustomerPageDto dto = new TeamCustomerPageDto();
        dto.setCurrentPage(2L);
        dto.setPageSize(20L);
        dto.setLevel(2);

        PageResult<TeamCustomerVo> result = teamCustomerService.getTeamCustomerPage(dto);

        assertThat(result.getTotalCount()).isEqualTo(1L);
        assertThat(result.getCurrentPage()).isEqualTo(2L);
        assertThat(result.getList()).singleElement().satisfies(teamCustomer -> {
            assertThat(teamCustomer.getNickname()).isEqualTo("😀*****");
            assertThat(teamCustomer.getPhone()).isEqualTo("+234 ******4582");
            assertThat(teamCustomer.getDialCode()).isNull();
            assertThat(teamCustomer.getQualified()).isNull();
            assertThat(teamCustomer.getDepositTotal()).isEqualByComparingTo("123.45");
            assertThat(teamCustomer.getWithdrawTotal()).isEqualByComparingTo("67.89");
        });
        verify(teamCustomerDao).getTeamCustomerPage(any(),
                org.mockito.ArgumentMatchers.eq(41L),
                org.mockito.ArgumentMatchers.eq(2));
    }

    /** 非 L1-L3 层级在查询持久化数据前失败。 */
    @Test
    void getTeamCustomerPageRejectsUnsupportedLevelBeforeQuerying() {
        TeamCustomerPageDto dto = new TeamCustomerPageDto();
        dto.setLevel(4);

        assertThatThrownBy(() -> teamCustomerService.getTeamCustomerPage(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Team level must be 1, 2, or 3.");

        verify(customerContextService, never()).requireCurrentCustomer();
        verify(teamCustomerDao, never()).getTeamCustomerPage(any(), any(), any());
    }

    /** Admin Team Customer 分页保留完整身份与运营字段。 */
    @Test
    void getCustomerTeamPageReturnsUnmaskedAdministrationFields() {
        CustomerTeamVo row = new CustomerTeamVo();
        row.setId(52L);
        row.setDialCode("234");
        row.setPhone("8051234582");
        row.setNickname("Ada");
        row.setRegistrationTime(Instant.parse("2026-08-01T12:00:00Z"));
        row.setRealCustomer(false);
        row.setStatus(true);
        row.setDepositTotal(new BigDecimal("123.45"));
        row.setWithdrawTotal(new BigDecimal("67.89"));
        row.setQualified(true);
        Page<CustomerTeamVo> page = new Page<>(1, 20, 1);
        page.setRecords(List.of(row));
        when(teamCustomerDao.getCustomerTeamPage(any(), any(), any())).thenReturn(page);
        CustomerTeamPageDto dto = new CustomerTeamPageDto();
        dto.setCustomerId(41L);
        dto.setCurrentPage(1L);
        dto.setPageSize(20L);
        dto.setLevel(1);

        PageResult<CustomerTeamVo> result = teamCustomerService.getCustomerTeamPage(dto);

        assertThat(result.getList()).singleElement().satisfies(teamCustomer -> {
            assertThat(teamCustomer.getPhone()).isEqualTo("8051234582");
            assertThat(teamCustomer.getNickname()).isEqualTo("Ada");
            assertThat(teamCustomer.getRealCustomer()).isFalse();
            assertThat(teamCustomer.getStatus()).isTrue();
            assertThat(teamCustomer.getQualified()).isTrue();
        });
        verify(teamCustomerDao).getCustomerTeamPage(any(),
                org.mockito.ArgumentMatchers.eq(41L),
                org.mockito.ArgumentMatchers.eq(1));
    }

    @Test
    void administrationTeamQueryDistinguishesCustomerSelectionAndLevel() {
        CustomerTeamPageDto missingCustomer = new CustomerTeamPageDto();
        missingCustomer.setLevel(1);
        CustomerTeamPageDto invalidLevel = new CustomerTeamPageDto();
        invalidLevel.setCustomerId(41L);
        invalidLevel.setLevel(4);

        assertThatThrownBy(() -> teamCustomerService.getCustomerTeamPage(
                missingCustomer))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Select a valid Customer for the Team query.");
        assertThatThrownBy(() -> teamCustomerService.getCustomerTeamPage(
                invalidLevel))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Team level must be 1, 2, or 3.");

        verify(customerContextService, never()).requireCustomer(any());
        verify(teamCustomerDao, never()).getCustomerTeamPage(any(), any(), any());
    }

    /** Team Info 保留 Customer 事实，并从 L1 团队人数派生直接注册人数。 */
    @Test
    void getCustomerTeamInfoCombinesCustomerFactsWithQueriedTeamCounts() {
        CustomerBo customer = customer();
        customer.setQualifiedCount(3L);
        CustomerTeamInfoVo queriedTeamInfo = new CustomerTeamInfoVo();
        queriedTeamInfo.setLevel1TeamCount(9L);
        queriedTeamInfo.setLevel1EverDepositedCustomerCount(4L);
        queriedTeamInfo.setLevel2TeamCount(5L);
        queriedTeamInfo.setLevel2EverDepositedCustomerCount(2L);
        queriedTeamInfo.setLevel3TeamCount(1L);
        queriedTeamInfo.setLevel3EverDepositedCustomerCount(0L);
        when(customerContextService.requireCustomer(41L)).thenReturn(customer);
        when(teamCustomerDao.selectCustomerTeamInfo(41L)).thenReturn(queriedTeamInfo);

        CustomerTeamInfoVo result = teamCustomerService.getCustomerTeamInfo(41L);

        assertThat(result.getInvitationCode()).isEqualTo("123456");
        assertThat(result.getReferralTier()).isEqualTo("GOLD");
        assertThat(result.getAutoTier()).isTrue();
        assertThat(result.getQualifiedCount()).isEqualTo(3L);
        assertThat(result.getDirectRegistrationCount()).isEqualTo(9L);
        assertThat(result.getLevel1TeamCount()).isEqualTo(9L);
        assertThat(result.getLevel1EverDepositedCustomerCount()).isEqualTo(4L);
        assertThat(result.getLevel2TeamCount()).isEqualTo(5L);
        assertThat(result.getLevel2EverDepositedCustomerCount()).isEqualTo(2L);
        assertThat(result.getLevel3TeamCount()).isEqualTo(1L);
        assertThat(result.getLevel3EverDepositedCustomerCount()).isZero();
    }

    /** Customer Administration 列表使用一次批量查询返回每个 Customer 的 L1 注册人数。 */
    @Test
    void getDirectRegistrationCountsReturnsZeroForCustomersWithoutLevelOneMembers() {
        CustomerDirectRegistrationCount firstCount = new CustomerDirectRegistrationCount();
        firstCount.setCustomerId(41L);
        firstCount.setDirectRegistrationCount(2L);
        CustomerDirectRegistrationCount secondCount = new CustomerDirectRegistrationCount();
        secondCount.setCustomerId(42L);
        secondCount.setDirectRegistrationCount(1L);
        when(teamCustomerDao.getDirectRegistrationCounts(List.of(41L, 42L, 43L)))
                .thenReturn(List.of(firstCount, secondCount));

        Map<Long, Long> counts = teamCustomerService.getDirectRegistrationCounts(
                List.of(41L, 42L, 43L));

        assertThat(counts).containsExactlyInAnyOrderEntriesOf(Map.of(
                41L, 2L,
                42L, 1L,
                43L, 0L));
        verify(teamCustomerDao).getDirectRegistrationCounts(List.of(41L, 42L, 43L));
    }

    /** Relationship 模块按输入顺序创建 L1-L3 并拒绝非法关系。 */
    @Test
    void createRelationshipsOwnsLevelMappingAndRelationshipValidation() {
        doReturn(true).when(teamCustomerService).saveBatch(any());

        teamCustomerService.createRelationships(List.of(11L, 12L, 13L), 21L);

        verify(teamCustomerService).saveBatch(argThat(relationships -> {
            var orderedRelationships = List.copyOf(relationships);
            return orderedRelationships.size() == 3
                    && orderedRelationships.get(0).getCustomerId().equals(11L)
                    && orderedRelationships.get(0).getLevel() == 1
                    && orderedRelationships.get(2).getCustomerId().equals(13L)
                    && orderedRelationships.get(2).getLevel() == 3
                    && orderedRelationships.stream().allMatch(
                            relationship -> relationship.getTeamCustomerId().equals(21L));
        }));
        assertThatThrownBy(() -> teamCustomerService.createRelationships(
                List.of(11L, 11L), 21L))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("The Invitation Code belongs to an invalid referral chain.")
                .hasRootCauseMessage("Referral ancestor Customer is duplicated")
                .rootCause()
                .hasMessageNotContaining("11")
                .hasMessageNotContaining("21");
        assertThatThrownBy(() -> teamCustomerService.createRelationships(
                List.of(11L, 21L), 21L))
                .isInstanceOf(IllegalConditionException.class)
                .hasRootCauseMessage(
                        "Referral Relationship cannot use the referred Customer as an ancestor");
        assertThatThrownBy(() -> teamCustomerService.createRelationships(
                List.of(1L, 2L, 3L, 4L), 21L))
                .isInstanceOf(UnknownErrorException.class)
                .hasMessage("Customer registration could not be completed.")
                .hasRootCauseMessage(
                        "Referral ancestor list exceeds the supported depth");
        assertThatThrownBy(() -> teamCustomerService.createRelationships(
                null, 21L))
                .isInstanceOf(UnknownErrorException.class)
                .hasRootCauseMessage("Referral ancestor list is missing");
        assertThatThrownBy(() -> teamCustomerService.createRelationships(
                List.of(11L), null))
                .isInstanceOf(UnknownErrorException.class)
                .hasRootCauseMessage("Referred Customer ID is missing");
        assertThatThrownBy(() -> teamCustomerService.createRelationships(
                java.util.Collections.singletonList(null), 21L))
                .isInstanceOf(IllegalConditionException.class)
                .hasRootCauseMessage("Referral ancestor Customer ID is missing");
    }

    /** 创建启用的当前 Customer 测试数据。 */
    private CustomerBo customer() {
        CustomerBo customer = new CustomerBo();
        customer.setId(41L);
        customer.setInvitationCode("123456");
        customer.setStatus(true);
        customer.setReferralTier("GOLD");
        customer.setAutoTier(true);
        return customer;
    }

    private ReferralTierBo tier(
            String name, int threshold, String rate, int sortOrder) {
        ReferralTierBo tier = new ReferralTierBo();
        tier.setTier(name);
        tier.setThreshold(threshold);
        tier.setRate(new BigDecimal(rate));
        tier.setSortOrder(sortOrder);
        return tier;
    }
}
