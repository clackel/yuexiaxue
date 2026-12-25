package moon.yukiss.service;

import moon.yukiss.entity.Article;
import moon.yukiss.entity.ArticleImage;
import moon.yukiss.utils.ArticleText;
import moon.yukiss.utils.ImageFile;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/** 保存文章时提前算好列表页需要的摘要、阅读时间、封面和图片尺寸，列表就不用再读正文。 */
@Service
public class ArticleSummarizer {
    private final UploadStorage storage;

    public ArticleSummarizer(UploadStorage storage) {
        this.storage = storage;
    }

    /** 写入 autoExcerpt 和 readMinutes，返回这篇文章的图片（第一项 position 为 0 时是封面） */
    public List<ArticleImage> summarize(Article article) {
        String plain = ArticleText.plain(article.getContent());
        article.setAutoExcerpt(ArticleText.excerpt(plain));
        article.setReadMinutes(ArticleText.readMinutes(plain));

        List<ArticleImage> images = new ArrayList<>();
        for (ArticleText.Image image : ArticleText.images(article.getContent())) {
            images.add(describe(image.url(), image.alt(), images.size() + 1));
        }
        ArticleImage cover = chooseCover(article.getCustomCover(), images);
        if (cover != null) {
            images.addFirst(cover);
        }
        return images;
    }

    private ArticleImage chooseCover(String customCover, List<ArticleImage> images) {
        if (customCover == null) {
            return images.isEmpty() ? null : copyAsCover(images.getFirst());
        }
        return images.stream()
                .filter(image -> image.getUrl().equals(customCover))
                .findFirst()
                .map(this::copyAsCover)
                .orElseGet(() -> describe(customCover, "", ArticleImage.COVER_POSITION));
    }

    private ArticleImage copyAsCover(ArticleImage source) {
        ArticleImage cover = new ArticleImage();
        cover.setPosition(ArticleImage.COVER_POSITION);
        cover.setUrl(source.getUrl());
        cover.setWidth(source.getWidth());
        cover.setHeight(source.getHeight());
        cover.setAlt(source.getAlt());
        return cover;
    }

    private ArticleImage describe(String url, String alt, int position) {
        ArticleImage image = new ArticleImage();
        image.setPosition(position);
        image.setUrl(url);
        image.setAlt(alt);
        ImageFile file = storage.read(url);
        if (file != null) {
            image.setWidth(file.width());
            image.setHeight(file.height());
        }
        return image;
    }
}
