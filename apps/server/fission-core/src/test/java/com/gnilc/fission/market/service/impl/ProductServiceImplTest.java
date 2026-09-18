package com.gnilc.fission.market.service.impl;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.image.service.ImageService;
import com.gnilc.fission.market.dao.ProductOrderDao;
import com.gnilc.fission.market.entity.bo.ProductBo;
import com.gnilc.fission.market.entity.bo.ProductCategoryBo;
import com.gnilc.fission.market.entity.dto.ProductDto;
import com.gnilc.fission.market.entity.enums.ProductStatus;
import com.gnilc.fission.market.service.ProductCategoryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 验证产品创建的名称和有效小数边界，以及图片引用未变时的编辑行为；持久化和锁依赖使用替身。 */
class ProductServiceImplTest {
    private ImageService imageService;
    private ProductCategoryService categoryService;
    private ProductOrderDao orderDao;
    private ProductServiceImpl service;

    @BeforeEach
    void setUp() {
        categoryService = mock(ProductCategoryService.class);
        imageService = mock(ImageService.class);
        orderDao = mock(ProductOrderDao.class);
        service = spy(new ProductServiceImpl(
                categoryService,
                orderDao,
                imageService,
                messages()));
    }

    @Test
    void createAcceptsOneHundredSupplementaryUnicodeCharacters() {
        ProductDto dto = product("\uD83D\uDE80".repeat(100));
        when(imageService.isReady(dto.getImageObjectKey())).thenReturn(true);
        when(categoryService.requireForUpdate(dto.getCategoryId())).thenReturn(new ProductCategoryBo());
        doReturn(true).when(service).save(any(ProductBo.class));

        service.create(dto);

        var product = org.mockito.ArgumentCaptor.forClass(ProductBo.class);
        verify(service).save(product.capture());
        assertThat(product.getValue().getName()).isEqualTo(dto.getName());
    }

    @Test
    void createAcceptsTrailingZerosBeyondTwoDecimalPlaces() {
        ProductDto dto = product("Product");
        dto.setAmount(new BigDecimal("12.12000"));
        dto.setDailyEarningRate(new BigDecimal("1.00000"));
        when(imageService.isReady(dto.getImageObjectKey())).thenReturn(true);
        when(categoryService.requireForUpdate(dto.getCategoryId())).thenReturn(new ProductCategoryBo());
        doReturn(true).when(service).save(any(ProductBo.class));

        service.create(dto);

        var product = org.mockito.ArgumentCaptor.forClass(ProductBo.class);
        verify(service).save(product.capture());
        assertThat(product.getValue().getAmount()).isEqualByComparingTo("12.12");
        assertThat(product.getValue().getDailyEarningRate()).isEqualByComparingTo("1.00");
    }

    @Test
    void createRejectsMoreThanOneHundredUnicodeCharactersWithoutWriting() {
        ProductDto dto = product("\uD83D\uDE80".repeat(101));

        assertThatThrownBy(() -> service.create(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Product name must be 1 to 100 characters without surrounding spaces or control characters.");
        verify(service, never()).save(any(ProductBo.class));
        verify(imageService, never()).isReady(any());
    }

    @Test
    void createRejectsWhitespaceOnlyNameWithoutWriting() {
        ProductDto dto = product("   ");

        assertThatThrownBy(() -> service.create(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Product name must be 1 to 100 characters without surrounding spaces or control characters.");
        verify(service, never()).save(any(ProductBo.class));
        verify(imageService, never()).isReady(any());
    }

    @Test
    void updateAllowsAnUnchangedImageReferenceAfterItsManagedImageWasDeleted() {
        ProductDto dto = product("Updated name");
        dto.setId(1L);
        dto.setStatus(ProductStatus.DISABLED);
        ProductBo existing = new ProductBo();
        existing.setId(1L);
        existing.setCategoryId(dto.getCategoryId());
        existing.setName("Original name");
        existing.setImageObjectKey(dto.getImageObjectKey());
        existing.setPeriodDays(dto.getPeriodDays());
        existing.setAmount(dto.getAmount());
        existing.setDailyEarningRate(dto.getDailyEarningRate());
        existing.setLevel(dto.getLevel());
        existing.setStatus(ProductStatus.ENABLED);
        doReturn(existing).when(service).requireForUpdate(dto.getId());
        when(orderDao.selectCount(any())).thenReturn(0L);
        doReturn(true).when(service).updateById(any(ProductBo.class));

        service.update(dto);

        verify(imageService, never()).isReady(any());
        verify(service).updateById(existing);
        assertThat(existing.getName()).isEqualTo("Updated name");
        assertThat(existing.getStatus()).isEqualTo(ProductStatus.DISABLED);
    }

    private ProductDto product(String name) {
        ProductDto dto = new ProductDto();
        dto.setCategoryId(1L);
        dto.setName(name);
        dto.setImageObjectKey("images/product.png");
        dto.setPeriodDays(30);
        dto.setAmount(new BigDecimal("100.00"));
        dto.setDailyEarningRate(new BigDecimal("1.00"));
        dto.setLevel(1);
        dto.setStatus(ProductStatus.ENABLED);
        return dto;
    }

    private I18nMessageService messages() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        return new I18nMessageService(source, "en-US");
    }
}
