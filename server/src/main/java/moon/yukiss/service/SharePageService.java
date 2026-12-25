package moon.yukiss.service;

import moon.yukiss.common.BusinessException;
import moon.yukiss.config.SiteProperties;
import moon.yukiss.entity.Article;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;

/**
 * 文章页的 HTML：在前端构建出的 index.html 里换上这篇文章的标题、摘要和封面图，
 * 这样分享到其他地方时能显示预览，页面内容仍由前端渲染。
 */
@Service
public class SharePageService {
    /** 与 web/index.html 中的注释对应 */
    static final String START = "<!--share:start-->";
    static final String END = "<!--share:end-->";

    private final Path indexFile;
    private final SiteProperties site;
    private volatile Template template;

    public SharePageService(@Value("${app.site.index-file}") String indexFile, SiteProperties site) {
        this.indexFile = Path.of(indexFile);
        this.site = site;
    }

    private record Template(String html, Instant modified) {
    }

    /** 没有改动过的首页 HTML，用于文章不存在时配合 404 状态返回 */
    public String index() {
        try {
            Instant modified = Files.getLastModifiedTime(indexFile).toInstant();
            Template current = template;
            if (current == null || !current.modified().equals(modified)) {
                current = new Template(Files.readString(indexFile), modified);
                template = current;
            }
            return current.html();
        } catch (IOException ex) {
            // Nginx 收到 503 会改为直接返回静态的 index.html
            throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "页面暂时不可用");
        }
    }

    public String article(Article article) {
        String html = index();
        int start = html.indexOf(START);
        int end = html.indexOf(END);
        if (start < 0 || end < start) {
            return html;
        }
        return html.substring(0, start) + tags(article) + html.substring(end + END.length());
    }

    private String tags(Article article) {
        String title = article.getTitle() + " - " + SiteProperties.NAME;
        String url = site.page("/articles/" + article.getId());
        String image = article.getCover() == null ? site.page("/og-image.jpg") : site.image(article.getCover().getUrl());
        StringBuilder tags = new StringBuilder();
        tags.append("<title>").append(HtmlUtils.htmlEscape(title, "UTF-8")).append("</title>\n");
        meta(tags, "name", "description", article.getExcerpt());
        link(tags, "canonical", url);
        meta(tags, "property", "og:type", "article");
        meta(tags, "property", "og:site_name", SiteProperties.NAME);
        meta(tags, "property", "og:title", article.getTitle());
        meta(tags, "property", "og:description", article.getExcerpt());
        meta(tags, "property", "og:url", url);
        meta(tags, "property", "og:image", image);
        meta(tags, "property", "article:published_time", article.getCreateTime().toInstant().toString());
        meta(tags, "property", "article:author", article.getAuthorNickname());
        meta(tags, "name", "twitter:card", "summary_large_image");
        return tags.toString();
    }

    private static void meta(StringBuilder tags, String attribute, String name, String content) {
        if (content != null && !content.isBlank()) {
            tags.append("    <meta ").append(attribute).append("=\"").append(name).append("\" content=\"")
                    .append(HtmlUtils.htmlEscape(content, "UTF-8")).append("\" />\n");
        }
    }

    private static void link(StringBuilder tags, String rel, String href) {
        tags.append("    <link rel=\"").append(rel).append("\" href=\"").append(HtmlUtils.htmlEscape(href, "UTF-8")).append("\" />\n");
    }
}
