package moon.yukiss.integration;

import moon.yukiss.service.ArticleViewService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.net.http.HttpRequest;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 读者和作者会走到的主要流程 */
class SiteFlowTest extends IntegrationTest {
    @Autowired
    private ArticleViewService viewService;

    @Test
    void registrationNeedsAnUnusedInviteCode() throws Exception {
        assertEquals(400, post("/user/register", null, Map.of("username", "guest", "password", PASSWORD)).status());

        String code = post("/admin/invites", admin, Map.of("days", 1)).data().get("code").asString();
        Map<String, String> form = Map.of("username", "guest", "password", PASSWORD, "inviteCode", " " + code.toLowerCase() + " ");
        assertEquals(200, post("/user/register", null, form).status());
        Reply second = post("/user/register", null, Map.of("username", "other", "password", PASSWORD, "inviteCode", code));

        assertEquals(400, second.status());
        assertTrue(second.body().contains("邀请码无效或已被使用"));
        assertEquals("guest", get("/admin/invites", admin).data().get(0).get("usedByNickname").asString());
    }

    @Test
    void listsCarrySummariesInsteadOfFullText() throws Exception {
        int id = publish(admin, "雪夜", "# 雪夜\n\n今晚下雪了。\n\n![窗外](https://example.com/snow.jpg)\n\n" + "很长的正文。".repeat(200), "日记");

        JsonNode item = get("/articles/page", null).data().get("items").get(0);

        assertFalse(item.has("content"));
        assertTrue(item.get("excerpt").asString().startsWith("今晚下雪了。"));
        assertEquals("https://example.com/snow.jpg", item.get("cover").get("url").asString());
        assertEquals(1, item.get("imageCount").asInt());
        assertEquals(3, item.get("readMinutes").asInt());
        assertTrue(get("/articles/" + id, null).data().get("content").asString().contains("很长的正文"));
    }

    @Test
    void draftsStayPrivateEverywhere() throws Exception {
        String reader = newReader("reader");
        int id = post("/articles", admin, Map.of("title", "秘密草稿", "content", "![](https://example.com/secret.png)", "status", "draft"))
                .data().get("id").asInt();

        for (String token : new String[]{null, reader}) {
            assertEquals(404, get("/articles/" + id, token).status());
            assertEquals(404, get("/articles/" + id + "/related", token).status());
            assertEquals(404, get("/comment/list?articleId=" + id, token).status());
            for (String path : List.of("/articles/page", "/articles/archive", "/gallery", "/articles/tags", "/feed.xml", "/sitemap.xml",
                    "/articles/page?keyword=%E7%A7%98%E5%AF%86%E8%8D%89%E7%A8%BF", "/articles/user/" + userId("boss"))) {
                Reply reply = get(path, token);
                assertEquals(200, reply.status(), path);
                assertFalse(reply.body().contains("秘密草稿") || reply.body().contains("secret.png"), path);
            }
        }
        assertEquals(404, get("/pages/articles/" + id, null).status());
        assertEquals(1, get("/articles/mine", admin).data().size());
    }

    @Test
    void savingFromAnOutdatedCopyIsRefused() throws Exception {
        int id = publish(admin, "标题", "正文");
        String loaded = get("/articles/" + id, admin).data().get("updateTime").asString();
        jdbc.update("UPDATE article SET update_time = DATE_ADD(update_time, INTERVAL 1 MINUTE) WHERE id = ?", id);
        String current = get("/articles/" + id, admin).data().get("updateTime").asString();

        assertEquals(409, put("/articles/" + id, admin, Map.of("title", "旧设备", "content", "x", "baseUpdateTime", loaded)).status());
        assertEquals(200, put("/articles/" + id, admin, Map.of("title", "新设备", "content", "x", "baseUpdateTime", current)).status());
        assertEquals(200, put("/articles/" + id, admin, Map.of("title", "脚本", "content", "x")).status());
    }

    @Test
    void searchMatchesLiterallyAcrossTitleAndBody() throws Exception {
        publish(admin, "月相日历", "正文提到 100% 的进度");
        publish(admin, "别的文章", "这里写着 1000 个字");

        assertEquals(List.of("月相日历"), titles("/articles/page?keyword=%E6%9C%88%E7%9B%B8"));
        assertEquals(List.of("月相日历"), titles("/articles/page?keyword=100%25"));
        // 单个字用不上全文索引，也要能搜到
        assertEquals(List.of("别的文章"), titles("/articles/page?keyword=%E5%AD%97"));
    }

    @Test
    void articlePagesLinkToNeighboursAndRelatedArticles() throws Exception {
        int first = publish(admin, "第一篇", "a", "画画");
        int second = publish(admin, "第二篇", "b", "画画");
        int third = publish(admin, "第三篇", "c", "日记");
        for (int id : List.of(first, second, third)) {
            jdbc.update("UPDATE article SET create_time = DATE_ADD('2026-01-01', INTERVAL ? DAY) WHERE id = ?", id, id);
        }

        JsonNode middle = get("/articles/" + second, null).data();

        assertEquals("第一篇", middle.get("previous").get("title").asString());
        assertEquals("第三篇", middle.get("next").get("title").asString());
        assertEquals("第一篇", get("/articles/" + second + "/related", null).data().get(0).get("title").asString());
        assertEquals(3, get("/articles/archive", null).data().size());
    }

    @Test
    void galleryShowsEveryPublishedPictureOnce() throws Exception {
        publish(admin, "画", "![甲](https://example.com/1.png) ![乙](https://example.com/2.png)");

        JsonNode page = get("/gallery", null).data();

        assertEquals(2, page.get("total").asInt());
        assertEquals("画", page.get("items").get(0).get("articleTitle").asString());
    }

    @Test
    void commentsNotifyAndCanBeModeratedByTheAdmin() throws Exception {
        String reader = newReader("reader");
        int article = publish(admin, "标题", "正文");
        int comment = post("/comment/add", reader, Map.of("articleId", article, "content", "你好 @boss")).data().get("id").asInt();

        assertEquals(1, get("/articles/" + article, null).data().get("commentCount").asInt());
        assertEquals(1, get("/notifications/unread-count", admin).data().get("count").asInt());
        JsonNode listed = get("/comment/list?articleId=" + article, admin).data().get("items").get(0);
        assertTrue(listed.get("canDelete").asBoolean());
        assertFalse(get("/comment/list?articleId=" + article, null).data().get("items").get(0).get("canDelete").asBoolean());

        assertEquals(200, delete("/comment/" + comment, admin).status());
        assertEquals(0, get("/articles/" + article, null).data().get("commentCount").asInt());
        assertEquals(0, get("/notifications/unread-count", admin).data().get("count").asInt());
    }

    @Test
    void likesBookmarksAndDeletionStayConsistent() throws Exception {
        String reader = newReader("reader");
        int article = publish(admin, "标题", "正文 ![](https://example.com/1.png)", "标签");
        assertEquals(200, send(request("/like?articleId=" + article, reader).POST(HttpRequest.BodyPublishers.noBody())).status());
        assertEquals(1, get("/articles/" + article, reader).data().get("likeCount").asInt());

        assertEquals(403, delete("/articles/" + article, reader).status());
        assertEquals(200, delete("/articles/" + article, admin).status());

        for (String table : List.of("article", "article_image", "article_tag", "article_like", "article_comment", "notification")) {
            assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class), table);
        }
    }

    @Test
    void repeatVisitsCountOnce() throws Exception {
        // 清掉其他用例留在内存里的计数
        viewService.flush();
        int article = publish(admin, "标题", "正文");
        get("/articles/" + article, null);
        get("/articles/" + article, null);
        viewService.flush();

        assertEquals(1, get("/articles/" + article, null).data().get("viewCount").asInt());
    }

    @Test
    void sharedLinksShowTitleSummaryAndCover() throws Exception {
        int article = publish(admin, "<script>alert(1)</script>\"引号\"", "第一段 & 摘要\n\n![](https://example.com/cover.png)");

        Reply page = get("/pages/articles/" + article, null);

        assertEquals(200, page.status());
        assertFalse(page.body().contains("<script>alert(1)"));
        assertTrue(page.body().contains("<meta property=\"og:image\" content=\"https://example.com/cover.png\" />"), page.body());
        assertTrue(page.body().contains("content=\"第一段 &amp; 摘要\""), page.body());
        assertTrue(page.body().contains("https://blog.example.com/articles/" + article));
        assertTrue(page.body().contains("<div id=\"app\">"));

        Reply missing = get("/pages/articles/99999", null);
        assertEquals(404, missing.status());
        assertTrue(missing.body().contains("<div id=\"app\">"));
    }

    @Test
    void feedAndSitemapAreValidXml() throws Exception {
        publish(admin, "A & B <c>", "正文 & 图 ![](https://example.com/a.png?x=1&y=2)");

        for (String path : List.of("/feed.xml", "/sitemap.xml")) {
            Reply reply = get(path, null);
            var document = DocumentBuilderFactory.newInstance().newDocumentBuilder()
                    .parse(new ByteArrayInputStream(reply.body().getBytes(StandardCharsets.UTF_8)));
            assertTrue(document.getDocumentElement().getTextContent().contains("https://blog.example.com/articles/1"), path);
        }
        assertTrue(get("/robots.txt", null).body().contains("Sitemap: https://blog.example.com/sitemap.xml"));
    }

    @Test
    void unknownAddressesAndMethodsAreClientErrors() throws Exception {
        assertEquals(404, get("/articles/abc/def", null).status());
        assertEquals(405, delete("/site", admin).status());
        assertEquals(415, send(request("/articles", admin).header("Content-Type", "text/plain")
                .POST(HttpRequest.BodyPublishers.ofString("x"))).status());
        assertNull(get("/user/me", admin).data().get("password"));
    }

    private List<String> titles(String path) throws Exception {
        return StreamSupport.stream(get(path, null).data().get("items").spliterator(), false)
                .map(item -> item.get("title").asString()).toList();
    }
}
