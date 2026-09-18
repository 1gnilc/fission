package com.gnilc.fission.content.service.impl;

import com.gnilc.common.exception.IllegalConditionException;
import com.gnilc.common.exception.InvalidArgumentException;
import com.gnilc.common.i18n.I18nMessageService;
import com.gnilc.fission.content.dao.NewsVariantDao;
import com.gnilc.fission.content.entity.bo.NewsBo;
import com.gnilc.fission.content.entity.dto.NewsQueryDto;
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

/** 验证发布时间闭区间输入和新闻删除职责，找不到父记录时不得先清理其从属语言行。 */
class NewsServiceImplTest {

    @Test
    void newsPageRejectsAPublicationRangeWhoseStartIsAfterItsEnd() {
        I18nMessageService messages = mock(I18nMessageService.class);
        NewsServiceImpl service = new NewsServiceImpl(
                mock(NewsVariantDao.class),
                mock(ImageService.class),
                mock(ContentVariantValidator.class),
                mock(ContentLocaleResolver.class),
                mock(ContentBodyHtmlProcessor.class),
                messages);
        NewsQueryDto query = new NewsQueryDto();
        query.setPublicationTimeFrom(Instant.parse("2026-08-14T12:00:01Z"));
        query.setPublicationTimeTo(Instant.parse("2026-08-14T12:00:00Z"));
        when(messages.get("system.content.news.publicationTime.range.invalid"))
                .thenReturn("publication range invalid");

        assertThatThrownBy(() -> service.getNewsPage(query))
                .isInstanceOf(InvalidArgumentException.class)
                .hasMessage("publication range invalid");
    }

    @Test
    void removingNewsPhysicallyRemovesItsOwnedVariants() {
        NewsVariantDao variants = mock(NewsVariantDao.class);
        NewsServiceImpl service = spy(new NewsServiceImpl(
                variants,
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

        verify(variants).delete(any());
        verify(service).removeById(7L);
    }

    @Test
    void removingMissingNewsDoesNotRemoveVariantsOrParent() {
        NewsVariantDao variants = mock(NewsVariantDao.class);
        I18nMessageService messages = mock(I18nMessageService.class);
        NewsServiceImpl service = spy(new NewsServiceImpl(
                variants,
                mock(ImageService.class),
                mock(ContentVariantValidator.class),
                mock(ContentLocaleResolver.class),
                mock(ContentBodyHtmlProcessor.class),
                messages));
        doReturn(null).when(service).getById(7L);

        assertThatThrownBy(() -> service.removeNews(7L))
                .isInstanceOf(IllegalConditionException.class);

        verify(variants, never()).delete(any());
        verify(service, never()).removeById(7L);
    }
}
