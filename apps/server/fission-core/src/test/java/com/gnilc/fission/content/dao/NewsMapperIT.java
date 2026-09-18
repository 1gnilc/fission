package com.gnilc.fission.content.dao;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gnilc.fission.content.entity.bo.NewsBo;
import com.gnilc.fission.content.entity.bo.NewsVariantBo;
import com.gnilc.fission.content.entity.dto.NewsQueryDto;
import com.gnilc.fission.content.entity.enums.ContentLocale;
import com.gnilc.fission.support.SystemContainerContextInitializer;
import com.gnilc.fission.support.SystemTestApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/** 验证多语言标题筛选与启用新闻的连接局部原子浏览量，防止并发读取覆盖增量。 */
@SpringBootTest(classes = SystemTestApplication.class)
@ActiveProfiles("test")
@ContextConfiguration(initializers = SystemContainerContextInitializer.class)
@Transactional
class NewsMapperIT {
    @Autowired
    private NewsDao news;
    @Autowired
    private NewsVariantDao variants;

    @Test
    void customQueriesFilterLocalizedTitlesAndAtomicallyIncrementEnabledViews() {
        NewsBo matching = news("images/matching.png", true, "2026-08-01T10:15:30Z");
        matching.setCreateTime(Instant.parse("2026-08-01T09:00:00.123456Z"));
        matching.setUpdateTime(Instant.parse("2026-08-01T10:00:00.654321Z"));
        NewsBo other = news("images/other.png", false, "2026-08-02T10:15:30Z");
        news.insert(matching);
        news.insert(other);
        variants.insert(variant(matching.getId(), "Exact localized title"));
        variants.insert(variant(other.getId(), "Other title"));
        NewsQueryDto query = new NewsQueryDto();
        query.setTitle("localized");

        var page = news.selectNewsPage(new Page<>(1, 20), query);

        assertThat(page.getTotal()).isEqualTo(1L);
        assertThat(page.getRecords()).singleElement().satisfies(item -> {
            assertThat(item.getId()).isEqualTo(matching.getId());
            assertThat(item.getCoverImageObjectKey()).isEqualTo("images/matching.png");
            assertThat(item.getCreateTime()).isEqualTo(matching.getCreateTime());
            assertThat(item.getUpdateTime()).isEqualTo(matching.getUpdateTime());
            assertThat(item.getPublicationTime())
                    .isEqualTo(Instant.parse("2026-08-01T10:15:30Z"));
            assertThat(item.getViewCount()).isZero();
            assertThat(item.getEnabled()).isTrue();
        });
        assertThat(news.incrementEnabledViewCount(matching.getId())).isEqualTo(1);
        assertThat(news.selectLastIncrementedViewCount()).isEqualTo(1L);
        assertThat(news.incrementEnabledViewCount(matching.getId())).isEqualTo(1);
        assertThat(news.selectLastIncrementedViewCount()).isEqualTo(2L);
        assertThat(news.incrementEnabledViewCount(other.getId())).isZero();
    }

    private NewsBo news(String objectKey, boolean enabled, String publicationTime) {
        NewsBo result = new NewsBo();
        result.setCoverImageObjectKey(objectKey);
        result.setEnabled(enabled);
        result.setPublicationTime(Instant.parse(publicationTime));
        result.setViewCount(0L);
        return result;
    }

    private NewsVariantBo variant(Long newsId, String title) {
        NewsVariantBo result = new NewsVariantBo();
        result.setNewsId(newsId);
        result.setLocale(ContentLocale.ENGLISH);
        result.setTitle(title);
        result.setBody("<p>Body</p>");
        return result;
    }
}
