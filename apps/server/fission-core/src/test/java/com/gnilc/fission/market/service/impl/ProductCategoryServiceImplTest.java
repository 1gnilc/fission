package com.gnilc.fission.market.service.impl;

import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.market.dao.ProductCategoryDao;
import com.gnilc.fission.market.dao.ProductDao;
import com.gnilc.fission.market.entity.bo.ProductCategoryBo;
import com.gnilc.fission.market.entity.dto.ProductCategoryDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

/** 验证分类创建时的名称码点边界和业务编码原样保存；持久化使用替身，不证明行锁行为。 */
class ProductCategoryServiceImplTest {
    private ProductCategoryServiceImpl service;

    @BeforeEach
    void setUp() {
        service = spy(new ProductCategoryServiceImpl(mock(ProductDao.class), messages()));
    }

    @Test
    void createAcceptsOneHundredSupplementaryUnicodeCharacters() {
        doReturn(true).when(service).save(any(ProductCategoryBo.class));
        ProductCategoryDto dto = category("\uD83D\uDE00".repeat(100));

        service.create(dto);

        var category = org.mockito.ArgumentCaptor.forClass(ProductCategoryBo.class);
        verify(service).save(category.capture());
        assertThat(category.getValue().getName()).isEqualTo(dto.getName());
    }

    @Test
    void createPreservesLowercaseCategoryCode() {
        doReturn(true).when(service).save(any(ProductCategoryBo.class));
        ProductCategoryDto dto = category("Device");
        dto.setCode("device");

        service.create(dto);

        var category = org.mockito.ArgumentCaptor.forClass(ProductCategoryBo.class);
        verify(service).save(category.capture());
        assertThat(category.getValue().getCode()).isEqualTo("device");
    }

    @Test
    void createRejectsMoreThanOneHundredUnicodeCharactersWithoutWriting() {
        ProductCategoryDto dto = category("\uD83D\uDE00".repeat(101));

        assertThatThrownBy(() -> service.create(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Product category name must be 1 to 100 characters without surrounding spaces or control characters.");
        verify(service, never()).save(any(ProductCategoryBo.class));
    }

    @Test
    void createRejectsWhitespaceOnlyNameWithoutWriting() {
        ProductCategoryDto dto = category("   ");

        assertThatThrownBy(() -> service.create(dto))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("Product category name must be 1 to 100 characters without surrounding spaces or control characters.");
        verify(service, never()).save(any(ProductCategoryBo.class));
    }

    private ProductCategoryDto category(String name) {
        ProductCategoryDto dto = new ProductCategoryDto();
        dto.setName(name);
        dto.setCode("UNICODE");
        return dto;
    }

    private I18nMessageService messages() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("i18n/system/messages");
        source.setDefaultEncoding("UTF-8");
        return new I18nMessageService(source, "en-US");
    }
}
