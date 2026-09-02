package com.gnilc.fission.content.service.impl;

import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.conditions.query.LambdaQueryChainWrapper;
import com.baomidou.mybatisplus.extension.conditions.update.LambdaUpdateChainWrapper;
import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.content.dao.AnnouncementVariantDao;
import com.gnilc.fission.content.entity.bo.AnnouncementBo;
import com.gnilc.fission.content.entity.bo.AnnouncementRecipientBo;
import com.gnilc.fission.content.entity.bo.AnnouncementVariantBo;
import com.gnilc.fission.content.entity.dto.AnnouncementDto;
import com.gnilc.fission.content.entity.dto.ContentVariantDto;
import com.gnilc.fission.content.entity.enums.AnnouncementScope;
import com.gnilc.fission.content.entity.enums.ContentLocale;
import com.gnilc.fission.content.service.AnnouncementRecipientService;
import com.gnilc.fission.content.support.ContentBodyHtmlProcessor;
import com.gnilc.fission.content.support.ContentLocaleResolver;
import com.gnilc.fission.content.support.ContentVariantValidator;
import com.gnilc.fission.customer.entity.bo.CustomerBo;
import com.gnilc.fission.customer.service.CustomerContextService;
import com.gnilc.fission.customer.service.CustomerService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AnnouncementServiceImplTest {
    private AnnouncementVariantDao announcementVariantDao;
    private AnnouncementRecipientService recipientService;
    private CustomerService customerService;
    private ContentVariantValidator variantValidator;
    private AnnouncementServiceImpl service;

    @BeforeEach
    void setUp() {
        announcementVariantDao = mock(AnnouncementVariantDao.class);
        recipientService = mock(AnnouncementRecipientService.class);
        customerService = mock(CustomerService.class);
        variantValidator = mock(ContentVariantValidator.class);
        I18nMessageService i18nMessageService = mock(I18nMessageService.class);
        when(i18nMessageService.get(any())).thenAnswer(invocation -> invocation.getArgument(0));
        service = spy(new AnnouncementServiceImpl(
                announcementVariantDao,
                recipientService,
                customerService,
                mock(CustomerContextService.class),
                variantValidator,
                mock(ContentLocaleResolver.class),
                mock(ContentBodyHtmlProcessor.class),
                i18nMessageService));
    }

    @Test
    void createsATargetedAnnouncementWithVariantsAndRecipientsInOneWorkflow() {
        ContentVariantDto variant = new ContentVariantDto();
        variant.setLocale(ContentLocale.ENGLISH);
        variant.setTitle("Targeted update");
        variant.setBody("<p>For selected Customers</p>");
        AnnouncementDto dto = new AnnouncementDto();
        dto.setScope(AnnouncementScope.SPECIFIC_CUSTOMERS);
        dto.setRecipientIds(List.of(41L, 42L));
        dto.setVariants(List.of(variant));
        CustomerBo first = new CustomerBo();
        first.setId(41L);
        CustomerBo second = new CustomerBo();
        second.setId(42L);
        when(customerService.listByIds(any())).thenReturn(List.of(first, second));
        @SuppressWarnings("unchecked")
        LambdaQueryChainWrapper<AnnouncementRecipientBo> recipientQuery =
                mock(LambdaQueryChainWrapper.class);
        doReturn(recipientQuery).when(recipientQuery)
                .select(any(SFunction[].class));
        doReturn(recipientQuery).when(recipientQuery)
                .eq(any(SFunction.class), any());
        when(recipientService.lambdaQuery()).thenReturn(recipientQuery);
        when(recipientQuery.list()).thenReturn(List.of());
        doAnswer(invocation -> {
            AnnouncementBo announcement = invocation.getArgument(0);
            announcement.setId(7L);
            return true;
        }).when(service).save(any(AnnouncementBo.class));

        service.createAnnouncement(dto);

        var announcement = org.mockito.ArgumentCaptor.forClass(AnnouncementBo.class);
        verify(service).save(announcement.capture());
        assertThat(announcement.getValue().getEnabled()).isFalse();
        assertThat(announcement.getValue().getScope())
                .isEqualTo(AnnouncementScope.SPECIFIC_CUSTOMERS);
        var storedVariant = org.mockito.ArgumentCaptor.forClass(AnnouncementVariantBo.class);
        verify(announcementVariantDao).insert(storedVariant.capture());
        assertThat(storedVariant.getValue().getAnnouncementId()).isEqualTo(7L);
        assertThat(storedVariant.getValue().getLocale()).isEqualTo(ContentLocale.ENGLISH);
        verify(recipientService).saveBatch(argThat(recipients -> {
            Set<Long> customerIds = recipients.stream()
                    .map(AnnouncementRecipientBo::getCustomerId)
                    .collect(Collectors.toSet());
            return recipients.size() == 2
                    && recipients.stream().allMatch(recipient ->
                    recipient.getAnnouncementId().equals(7L))
                    && customerIds.equals(Set.of(41L, 42L));
        }));
        verify(variantValidator).validate(dto.getVariants());
    }

    @Test
    void rejectsMoreThanOneThousandRecipientsBeforeReadingOrWritingCustomers() {
        AnnouncementDto dto = new AnnouncementDto();
        dto.setScope(AnnouncementScope.SPECIFIC_CUSTOMERS);
        dto.setRecipientIds(LongStream.rangeClosed(1, 1_001).boxed().toList());
        dto.setVariants(List.of());

        assertThatThrownBy(() -> service.createAnnouncement(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("system.content.announcement.recipients.limit");

        verify(customerService, never()).listByIds(any());
        verify(service, never()).save(any(AnnouncementBo.class));
    }

    @Test
    void enabledAnnouncementRejectsScopeChangesBeforeReplacingChildren() {
        AnnouncementBo announcement = new AnnouncementBo();
        announcement.setId(7L);
        announcement.setEnabled(true);
        announcement.setScope(AnnouncementScope.SPECIFIC_CUSTOMERS);
        doReturn(announcement).when(service).requireAnnouncementForUpdate(7L);
        AnnouncementDto dto = new AnnouncementDto();
        dto.setScope(AnnouncementScope.ALL_CUSTOMERS);
        dto.setRecipientIds(List.of());
        dto.setVariants(List.of());

        assertThatThrownBy(() -> service.updateAnnouncement(7L, dto))
                .isInstanceOf(IllegalConditionException.class)
                .hasMessage("system.content.announcement.scope.enabled");

        verify(announcementVariantDao, never()).delete(any());
        verify(service, never()).updateById(any(AnnouncementBo.class));
    }

    @Test
    void enablingADisabledAnnouncementRecordsItsPublicationTime() {
        AnnouncementBo announcement = new AnnouncementBo();
        announcement.setId(7L);
        announcement.setEnabled(false);
        announcement.setScope(AnnouncementScope.ALL_CUSTOMERS);
        doReturn(announcement).when(service).requireAnnouncementForUpdate(7L);
        doReturn(true).when(service).updateById(any(AnnouncementBo.class));
        Instant before = Instant.now();

        service.enableAnnouncement(7L);

        var updated = org.mockito.ArgumentCaptor.forClass(AnnouncementBo.class);
        verify(service).updateById(updated.capture());
        assertThat(updated.getValue().getEnabled()).isTrue();
        assertThat(updated.getValue().getPublishedAt()).isBetween(before, Instant.now());
    }

    @Test
    void removingAnnouncementPhysicallyRemovesItsOwnedVariants() {
        AnnouncementBo announcement = new AnnouncementBo();
        announcement.setId(7L);
        doReturn(announcement).when(service).requireAnnouncementForUpdate(7L);
        @SuppressWarnings("unchecked")
        LambdaUpdateChainWrapper<AnnouncementRecipientBo> recipientUpdate =
                mock(LambdaUpdateChainWrapper.class);
        when(recipientService.lambdaUpdate()).thenReturn(recipientUpdate);
        doReturn(recipientUpdate).when(recipientUpdate)
                .eq(any(SFunction.class), any());
        doReturn(true).when(recipientUpdate).remove();
        doReturn(true).when(service).removeById(7L);

        service.removeAnnouncement(7L);

        verify(announcementVariantDao).delete(any());
        verify(service).removeById(7L);
    }
}
