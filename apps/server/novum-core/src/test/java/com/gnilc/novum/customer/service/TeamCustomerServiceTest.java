package com.gnilc.novum.customer.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.common.utils.PageResult;
import com.gnilc.novum.customer.dao.TeamCustomerDao;
import com.gnilc.novum.customer.entity.bo.CustomerBo;
import com.gnilc.novum.customer.entity.bo.TeamOverviewCounts;
import com.gnilc.novum.customer.entity.dto.TeamCustomerPageDto;
import com.gnilc.novum.customer.entity.vo.TeamCustomerVo;
import com.gnilc.novum.customer.entity.vo.TeamOverviewVo;
import com.gnilc.novum.customer.service.impl.TeamCustomerServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.time.Instant;
import java.math.BigDecimal;
import java.util.List;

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
    private final TeamCustomerDao teamCustomerDao = mock(TeamCustomerDao.class);
    private final CustomerContextService customerContextService = mock(CustomerContextService.class);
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
                new I18nMessageService(source, "en-US")));
    }

    /** Team Overview 使用当前 Customer 和持久化聚合计数。 */
    @Test
    void getTeamOverviewUsesCurrentCustomerAndRepositoryCounts() {
        CustomerBo customer = customer();
        TeamOverviewCounts counts = new TeamOverviewCounts();
        counts.setDirectRegistrationCount(2L);
        counts.setQualifiedDirectReferralCount(1L);
        counts.setTotalTeamSize(4L);
        counts.setLevel1Count(2L);
        counts.setLevel2Count(1L);
        counts.setLevel3Count(1L);
        when(customerContextService.requireCurrentCustomer()).thenReturn(customer);
        when(teamCustomerDao.getOverviewCounts(41L)).thenReturn(counts);

        TeamOverviewVo overview = teamCustomerService.getTeamOverview();

        assertThat(overview.getDirectRegistrationCount()).isEqualTo(2L);
        assertThat(overview.getQualifiedDirectReferralCount()).isEqualTo(1L);
        assertThat(overview.getTotalTeamSize()).isEqualTo(4L);
        assertThat(overview.getInvitationCode()).isEqualTo("123456");
        verify(teamCustomerDao).getOverviewCounts(41L);
    }

    /** Team Customer 分页在输出边界完成隐私脱敏。 */
    @Test
    void getTeamCustomerPageMasksPrivateFieldsAndOmitsNonL1Qualification() {
        CustomerBo customer = customer();
        TeamCustomerVo row = new TeamCustomerVo();
        row.setAvatar("images/customer.webp");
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
                .isInstanceOf(IllegalConditionException.class);
        assertThatThrownBy(() -> teamCustomerService.createRelationships(
                List.of(11L, 21L), 21L))
                .isInstanceOf(IllegalConditionException.class);
        assertThatThrownBy(() -> teamCustomerService.createRelationships(
                List.of(1L, 2L, 3L, 4L), 21L))
                .isInstanceOf(RuntimeException.class);
    }

    /** 创建启用的当前 Customer 测试数据。 */
    private CustomerBo customer() {
        CustomerBo customer = new CustomerBo();
        customer.setId(41L);
        customer.setInvitationCode("123456");
        customer.setStatus(true);
        return customer;
    }
}
