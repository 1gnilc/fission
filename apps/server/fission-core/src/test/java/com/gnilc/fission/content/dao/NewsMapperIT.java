package com.gnilc.fission.content.dao;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.gnilc.fission.content.entity.bo.NewsBo;
import com.gnilc.fission.content.entity.bo.NewsVariantBo;
import com.gnilc.fission.content.entity.dto.NewsPageDto;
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

@SpringBootTest(classes = SystemTestApplication.class)
@ActiveProfiles("test")
@ContextConfiguration(initializers = SystemContainerContextInitializer.class)
@Transactional
class NewsMapperIT {
    @Autowired
    private NewsDao newsDao;
    @Autowired
    private NewsVariantDao newsVariantDao;

    @Test
    void customQueriesFilterLocalizedTitlesAndAtomicallyIncrementEnabledViews() {
        NewsBo matching = newsRecord("images/matching.png", true, "2026-08-01T10:15:30Z");
        NewsBo other = newsRecord("images/other.png", false, "2026-08-02T10:15:30Z");
        newsDao.insert(matching);
        newsDao.insert(other);
        newsVariantDao.insert(variant(matching.getId(), "Exact localized title"));
        newsVariantDao.insert(variant(other.getId(), "Other title"));
        NewsPageDto query = new NewsPageDto();
        query.setTitle("localized");

        var page = newsDao.selectAdminPage(new Page<>(1, 20), query);

        assertThat(page.getRecords()).extracting(NewsBo::getId)
                .containsExactly(matching.getId());
        assertThat(newsDao.incrementEnabledViewCount(matching.getId())).isEqualTo(1);
        assertThat(newsDao.selectLastIncrementedViewCount()).isEqualTo(1L);
        assertThat(newsDao.incrementEnabledViewCount(matching.getId())).isEqualTo(1);
        assertThat(newsDao.selectLastIncrementedViewCount()).isEqualTo(2L);
        assertThat(newsDao.incrementEnabledViewCount(other.getId())).isZero();
    }

    private NewsBo newsRecord(String objectKey, boolean enabled, String publicationTime) {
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
