package com.gnilc.fission.content.service.impl;

import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.content.dao.NewsVariantDao;
import com.gnilc.fission.content.entity.bo.NewsBo;
import com.gnilc.fission.content.entity.dto.NewsPageDto;
import com.gnilc.fission.content.support.ContentBodyHtmlProcessor;
import com.gnilc.fission.content.support.ContentLocaleResolver;
import com.gnilc.fission.content.support.ContentVariantValidator;
import com.gnilc.fission.image.service.ImageService;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NewsServiceImplTest {

    @Test
    void adminPageRejectsAPublicationRangeWhoseStartIsAfterItsEnd() {
        I18nMessageService i18nMessageService = mock(I18nMessageService.class);
        NewsServiceImpl service = new NewsServiceImpl(
                mock(NewsVariantDao.class),
                mock(ImageService.class),
                mock(ContentVariantValidator.class),
                mock(ContentLocaleResolver.class),
                mock(ContentBodyHtmlProcessor.class),
                i18nMessageService);
        NewsPageDto query = new NewsPageDto();
        query.setPublicationTimeFrom(Instant.parse("2026-08-14T12:00:01Z"));
        query.setPublicationTimeTo(Instant.parse("2026-08-14T12:00:00Z"));
        when(i18nMessageService.get("system.content.news.publicationTime.range.invalid"))
                .thenReturn("publication range invalid");

        assertThatThrownBy(() -> service.getNewsPage(query))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("publication range invalid");
    }

    @Test
    void removingNewsPhysicallyRemovesItsOwnedVariants() {
        NewsVariantDao newsVariantDao = mock(NewsVariantDao.class);
        NewsServiceImpl service = spy(new NewsServiceImpl(
                newsVariantDao,
                mock(ImageService.class),
                mock(ContentVariantValidator.class),
                mock(ContentLocaleResolver.class),
                mock(ContentBodyHtmlProcessor.class),
                mock(I18nMessageService.class)));
        NewsBo news = new NewsBo();
        news.setId(7L);
        doReturn(news).when(service).getById(7L);
        doReturn(true).when(service).removeById(7L);

        service.removeNews(7L);

        verify(newsVariantDao).delete(any());
        verify(service).removeById(7L);
    }

    @Test
    void removingMissingNewsDoesNotRemoveVariantsOrParent() {
        NewsVariantDao newsVariantDao = mock(NewsVariantDao.class);
        I18nMessageService i18nMessageService = mock(I18nMessageService.class);
        NewsServiceImpl service = spy(new NewsServiceImpl(
                newsVariantDao,
                mock(ImageService.class),
                mock(ContentVariantValidator.class),
                mock(ContentLocaleResolver.class),
                mock(ContentBodyHtmlProcessor.class),
                i18nMessageService));
        doReturn(null).when(service).getById(7L);

        assertThatThrownBy(() -> service.removeNews(7L))
                .isInstanceOf(IllegalConditionException.class);

        verify(newsVariantDao, never()).delete(any());
        verify(service, never()).removeById(7L);
    }
}
