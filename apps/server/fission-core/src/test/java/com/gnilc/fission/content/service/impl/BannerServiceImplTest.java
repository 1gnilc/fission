package com.gnilc.fission.content.service.impl;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.content.entity.bo.BannerBo;
import com.gnilc.fission.content.entity.dto.BannerDto;
import com.gnilc.fission.content.support.TransactionScopedContentLock;
import com.gnilc.fission.image.service.ImageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BannerServiceImplTest {
    private ImageService imageService;
    private BannerServiceImpl service;

    @BeforeEach
    void setUp() {
        imageService = mock(ImageService.class);
        I18nMessageService i18nMessageService = mock(I18nMessageService.class);
        when(i18nMessageService.get("system.content.banner.sort.invalid"))
                .thenReturn("Banner display order must be a non-negative integer.");
        service = spy(new BannerServiceImpl(
                imageService,
                mock(TransactionScopedContentLock.class),
                i18nMessageService));
    }

    @Test
    void createPersistsSubmittedSortAndStartsDisabled() {
        BannerDto dto = banner("images/banner.png", 6);
        when(imageService.isReady(dto.getImageObjectKey())).thenReturn(true);
        doReturn(true).when(service).save(any(BannerBo.class));

        service.createBanner(dto);

        var banner = org.mockito.ArgumentCaptor.forClass(BannerBo.class);
        verify(service).save(banner.capture());
        assertThat(banner.getValue().getImageObjectKey()).isEqualTo(dto.getImageObjectKey());
        assertThat(banner.getValue().getSort()).isEqualTo(6);
        assertThat(banner.getValue().getEnabled()).isFalse();
    }

    @Test
    void createRejectsNegativeSortWithoutWriting() {
        BannerDto dto = banner("images/banner.png", -1);
        when(imageService.isReady(dto.getImageObjectKey())).thenReturn(true);

        assertThatThrownBy(() -> service.createBanner(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Banner display order must be a non-negative integer.");
        verify(service, never()).save(any(BannerBo.class));
    }

    private BannerDto banner(String imageObjectKey, int sort) {
        BannerDto dto = new BannerDto();
        dto.setImageObjectKey(imageObjectKey);
        dto.setSort(sort);
        return dto;
    }
}
