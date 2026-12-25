package moon.yukiss.config;

import moon.yukiss.entity.Article;
import moon.yukiss.entity.ArticleImage;
import moon.yukiss.mapper.ArticleMapper;
import moon.yukiss.service.ArticleSummarizer;
import moon.yukiss.service.UploadStorage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.util.List;

/** 启动时给旧图片补小图、给旧文章补摘要和封面；已经处理过的会跳过。 */
@Component
@ConditionalOnProperty(name = "app.startup-backfill.enabled", havingValue = "true", matchIfMissing = true)
public class StartupBackfill implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(StartupBackfill.class);

    private final UploadStorage storage;
    private final ArticleMapper articleMapper;
    private final ArticleSummarizer summarizer;
    private final TransactionTemplate transaction;

    public StartupBackfill(
            UploadStorage storage,
            ArticleMapper articleMapper,
            ArticleSummarizer summarizer,
            TransactionTemplate transaction
    ) {
        this.storage = storage;
        this.articleMapper = articleMapper;
        this.summarizer = summarizer;
        this.transaction = transaction;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            int prepared = storage.prepareExisting();
            if (prepared > 0) {
                log.info("Prepared {} existing upload(s)", prepared);
            }
        } catch (IOException ex) {
            log.warn("Could not prepare existing uploads", ex);
        }
        List<Article> articles = articleMapper.listWithoutSummary();
        for (Article article : articles) {
            transaction.executeWithoutResult(status -> summarize(article));
        }
        if (!articles.isEmpty()) {
            log.info("Summarized {} existing article(s)", articles.size());
        }
    }

    private void summarize(Article article) {
        List<ArticleImage> images = summarizer.summarize(article);
        articleMapper.updateSummary(article);
        articleMapper.deleteImagesByArticleId(article.getId());
        if (!images.isEmpty()) {
            articleMapper.insertImages(article.getId(), images);
        }
    }
}
