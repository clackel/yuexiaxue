package moon.yukiss.controller;

import moon.yukiss.common.BusinessException;
import moon.yukiss.common.PageResult;
import moon.yukiss.config.SiteProperties;
import moon.yukiss.entity.Article;
import moon.yukiss.service.ArticleService;
import moon.yukiss.service.SharePageService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.HtmlUtils;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 直接返回给浏览器、搜索引擎和 RSS 阅读器的页面，由 Nginx 转发过来。都不需要登录，也看不到草稿。 */
@RestController
public class PageController {
    private static final int FEED_SIZE = 20;
    private static final MediaType HTML = new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8);
    private static final MediaType XML = new MediaType(MediaType.APPLICATION_XML, StandardCharsets.UTF_8);
    private static final MediaType TEXT = new MediaType(MediaType.TEXT_PLAIN, StandardCharsets.UTF_8);
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter RSS_TIME = DateTimeFormatter.RFC_1123_DATE_TIME.withLocale(Locale.US).withZone(ZONE);

    private final ArticleService articleService;
    private final SharePageService sharePageService;
    private final SiteProperties site;

    public PageController(ArticleService articleService, SharePageService sharePageService, SiteProperties site) {
        this.articleService = articleService;
        this.sharePageService = sharePageService;
        this.site = site;
    }

    /** 对应网站上的 /articles/{id}。文章不存在时返回 404 状态，页面照样能打开并显示“没有找到” */
    @GetMapping("/pages/articles/{id}")
    public ResponseEntity<String> article(@PathVariable Integer id) {
        try {
            return html(HttpStatus.OK, sharePageService.article(articleService.getById(id)));
        } catch (BusinessException ex) {
            if (ex.getStatus() != HttpStatus.NOT_FOUND) {
                throw ex;
            }
            return html(HttpStatus.NOT_FOUND, sharePageService.index());
        }
    }

    @GetMapping("/feed.xml")
    public ResponseEntity<String> feed() {
        PageResult<Article> latest = articleService.page(1, FEED_SIZE, null, "published", null, "all");
        StringBuilder xml = new StringBuilder("""
                <?xml version="1.0" encoding="UTF-8"?>
                <rss version="2.0" xmlns:atom="http://www.w3.org/2005/Atom" xmlns:dc="http://purl.org/dc/elements/1.1/">
                <channel>
                """);
        element(xml, "title", SiteProperties.NAME);
        element(xml, "link", site.page("/"));
        element(xml, "description", "写点日常，画点画。");
        element(xml, "language", "zh-CN");
        xml.append("<atom:link href=\"").append(escape(site.page("/feed.xml"))).append("\" rel=\"self\" type=\"application/rss+xml\"/>\n");
        for (Article article : latest.getItems()) {
            String url = site.page("/articles/" + article.getId());
            xml.append("<item>\n");
            element(xml, "title", article.getTitle());
            element(xml, "link", url);
            element(xml, "guid", url);
            element(xml, "pubDate", RSS_TIME.format(article.getCreateTime().toInstant()));
            element(xml, "dc:creator", article.getAuthorNickname());
            article.getTags().forEach(tag -> element(xml, "category", tag));
            // 阅读器按 HTML 显示 description，所以要先转义一次正文，再整体转义一次
            StringBuilder description = new StringBuilder();
            if (article.getCover() != null) {
                description.append("<p><img src=\"").append(escape(site.image(article.getCover().getUrl()))).append("\" alt=\"\"></p>");
            }
            description.append("<p>").append(escape(article.getExcerpt())).append("</p>");
            element(xml, "description", description.toString());
            xml.append("</item>\n");
        }
        xml.append("</channel>\n</rss>\n");
        return cached(XML, xml.toString());
    }

    @GetMapping("/sitemap.xml")
    public ResponseEntity<String> sitemap() {
        StringBuilder xml = new StringBuilder("""
                <?xml version="1.0" encoding="UTF-8"?>
                <urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">
                """);
        for (String path : List.of("/", "/gallery", "/archive", "/tools")) {
            xml.append("<url><loc>").append(escape(site.page(path))).append("</loc></url>\n");
        }
        for (Article article : articleService.listArchive()) {
            xml.append("<url><loc>").append(escape(site.page("/articles/" + article.getId()))).append("</loc><lastmod>")
                    .append(day(article.getCreateTime())).append("</lastmod></url>\n");
        }
        xml.append("</urlset>\n");
        return cached(XML, xml.toString());
    }

    @GetMapping("/robots.txt")
    public ResponseEntity<String> robots() {
        return cached(TEXT, """
                User-agent: *
                Disallow: /api/
                Allow: /api/uploads/
                Disallow: /admin
                Disallow: /editor
                Disallow: /settings
                Disallow: /search

                Sitemap: %s
                """.formatted(site.page("/sitemap.xml")));
    }

    private static ResponseEntity<String> html(HttpStatus status, String body) {
        return ResponseEntity.status(status).contentType(HTML).cacheControl(CacheControl.noCache()).body(body);
    }

    private static ResponseEntity<String> cached(MediaType type, String body) {
        return ResponseEntity.ok().contentType(type).cacheControl(CacheControl.maxAge(Duration.ofMinutes(10)).cachePublic()).body(body);
    }

    private static void element(StringBuilder xml, String name, String text) {
        xml.append('<').append(name).append('>').append(escape(text)).append("</").append(name).append(">\n");
    }

    private static String day(Date date) {
        return date.toInstant().atZone(ZONE).toLocalDate().toString();
    }

    /** 转义并去掉 XML 不允许的控制字符，否则整个文件都无法解析 */
    private static String escape(String text) {
        return text == null ? "" : HtmlUtils.htmlEscapeDecimal(text, "UTF-8")
                .replaceAll("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F\\uFFFE\\uFFFF]", "");
    }
}
