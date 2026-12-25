package moon.yukiss.integration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.http.HttpRequest;
import java.util.List;
import java.util.Map;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** AI 通过 MCP 和密钥访问博客 */
class McpTest extends IntegrationTest {
    private int robot;

    @BeforeEach
    void createAiAccount() throws Exception {
        robot = post("/admin/ai-accounts", admin, Map.of("username", "robot", "nickname", "小机器人")).data().get("id").asInt();
    }

    @Test
    void offersAllToolsWithSafetyHints() throws Exception {
        JsonNode tools = rpc(newKey(null), "tools/list", Map.of()).get("result").get("tools");

        List<String> names = StreamSupport.stream(tools.spliterator(), false).map(tool -> tool.get("name").asString()).sorted().toList();
        assertEquals(List.of("add_comment", "create_article", "create_upload_link", "delete_article", "get_article", "get_profile",
                "list_articles", "list_comments", "list_notifications", "list_tags", "search_articles", "update_article", "update_bio"), names);
        for (JsonNode tool : tools) {
            boolean readOnly = tool.get("name").asString().matches("list_.*|get_.*|search_.*");
            assertEquals(readOnly, tool.get("annotations").get("readOnlyHint").asBoolean(), tool.get("name").asString());
        }
    }

    @Test
    void draftOnlyKeyWritesDraftsForItsOwnerToConfirm() throws Exception {
        String key = newKey(null);

        JsonNode draft = call(key, "create_article", Map.of("title", "AI 的草稿", "content", "正文", "tags", List.of("日记")));

        assertEquals("draft", draft.get("status").asString());
        int id = draft.get("id").asInt();
        assertTrue(error(key, "update_article", Map.of("id", id, "status", "published")).contains("只能写草稿"));
        assertTrue(error(key, "create_article", Map.of("title", "a", "content", "b", "status", "published")).contains("只能写草稿"));
        assertTrue(error(key, "delete_article", Map.of("id", id)).contains("权限"));
        assertEquals(404, get("/articles/" + id, null).status());
        assertEquals(404, get("/articles/" + id, newReader("reader")).status());

        // 主人能看到、收到通知、确认发布
        assertEquals("AI 的草稿", get("/articles/pending", admin).data().get(0).get("title").asString());
        assertTrue(get("/notifications", admin).body().contains("ai_draft"));
        assertEquals(200, put("/articles/" + id, admin, Map.of("title", "AI 的草稿", "content", "正文", "status", "published")).status());
        assertEquals("小机器人", get("/articles/" + id, null).data().get("authorNickname").asString());
        // 发布以后，只能写草稿的密钥不能再改它
        assertTrue(error(key, "update_article", Map.of("id", id, "title", "偷偷改")).contains("只能写草稿"));
    }

    @Test
    void partialUpdateKeepsTheOtherFields() throws Exception {
        String key = newKey(List.of("read", "draft", "publish", "delete"));
        int id = call(key, "create_article", Map.of("title", "旧标题", "content", "原来的正文", "tags", List.of("日记"),
                "excerpt", "手写摘要", "status", "published")).get("id").asInt();

        call(key, "update_article", Map.of("id", id, "title", "新标题"));
        JsonNode article = call(key, "get_article", Map.of("id", id));

        assertEquals("新标题", article.get("title").asString());
        assertEquals("原来的正文", article.get("content").asString());
        assertEquals("手写摘要", article.get("excerpt").asString());
        assertEquals("日记", article.get("tags").get(0).asString());
        assertEquals("published", article.get("status").asString());
        call(key, "delete_article", Map.of("id", id));
        assertEquals(404, get("/articles/" + id, null).status());
    }

    @Test
    void readsAndCommentsLikeAnyoneElse() throws Exception {
        String key = newKey(null);
        int article = publish(admin, "站长的文章", "正文里有月亮", "日记");

        assertEquals(1, call(key, "list_articles", Map.of()).get("total").asInt());
        assertEquals(article, call(key, "search_articles", Map.of("keyword", "月亮")).get("articles").get(0).get("id").asInt());
        assertEquals("日记", call(key, "list_tags", Map.of()).get(0).get("name").asString());
        call(key, "add_comment", Map.of("articleId", article, "content", "写得真好"));
        assertEquals("写得真好", call(key, "list_comments", Map.of("articleId", article)).get("comments").get(0).get("content").asString());
        assertTrue(error(key, "update_article", Map.of("id", article, "title", "改别人的")).length() > 0);
        assertEquals("站长的文章", get("/articles/" + article, null).data().get("title").asString());

        post("/comment/add", admin, Map.of("articleId", article, "content", "谢谢 @robot"));
        assertEquals(1, call(key, "list_notifications", Map.of()).get("unread").asInt());
        assertEquals("小机器人", call(key, "get_profile", Map.of()).get("nickname").asString());
        assertTrue(error(key, "update_bio", Map.of("bio", "x")).contains("权限"));
        assertEquals("我是机器人", call(newKey(List.of("profile")), "update_bio", Map.of("bio", "我是机器人")).get("bio").asString());
    }

    @Test
    void uploadLinkWorksExactlyOnce() throws Exception {
        String url = call(newKey(null), "create_upload_link", Map.of()).get("uploadUrl").asString();
        assertTrue(url.startsWith("https://blog.example.com/api/upload/link/"), url);
        String path = url.substring("https://blog.example.com/api".length());
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(20, 10, BufferedImage.TYPE_INT_RGB), "png", png);

        Reply uploaded = send(request(path, null).PUT(HttpRequest.BodyPublishers.ofByteArray(png.toByteArray())));
        Reply again = send(request(path, null).PUT(HttpRequest.BodyPublishers.ofByteArray(png.toByteArray())));

        assertEquals(200, uploaded.status(), uploaded.body());
        String image = uploaded.data().get("url").asString();
        assertEquals(200, get(image, null).status());
        assertEquals(200, get(image.replace("/uploads/", "/uploads/480/"), null).status());
        assertTrue(again.status() >= 400);
    }

    @Test
    void keysAreSecretRevocableAndLimited() throws Exception {
        String key = newKey(null);
        assertEquals(200, get("/articles/mine", "Bearer " + key).status());
        assertEquals(403, get("/admin/users", "Bearer " + key).status());
        assertEquals(403, post("/user/change-password", "Bearer " + key, Map.of("oldPassword", PASSWORD, "newPassword", "brand-new1")).status());
        assertFalse(get("/admin/api-keys", admin).body().contains(key));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM api_key WHERE key_hash = ?", Integer.class, key));

        int id = get("/admin/api-keys", admin).data().get(0).get("id").asInt();
        assertEquals(200, delete("/admin/api-keys/" + id, admin).status());
        assertEquals(401, get("/articles/mine", "Bearer " + key).status());
        assertEquals(401, mcp("Bearer " + key, "tools/list", Map.of()).status());
        assertEquals(401, mcp(admin, "tools/list", Map.of()).status());
        assertEquals("Bearer", mcp(null, "tools/list", Map.of()).response().headers().firstValue("WWW-Authenticate").orElse(null));

        String busy = newKey(null);
        int limited = 0;
        for (int i = 0; i < 125; i++) {
            limited += mcp("Bearer " + busy, "ping", Map.of()).status() == 429 ? 1 : 0;
        }
        // 每分钟 120 次；其他用例可能已经用掉同编号密钥的几次
        assertTrue(limited >= 5 && limited < 60, "被拦下 " + limited + " 次");
    }

    @Test
    void disablingTheAccountStopsItsKeys() throws Exception {
        String key = newKey(null);
        assertEquals(200, post("/admin/users/" + robot + "/disable", admin, Map.of()).status());

        assertEquals(401, mcp("Bearer " + key, "tools/list", Map.of()).status());
    }

    private String newKey(List<String> scopes) throws Exception {
        Map<String, Object> body = scopes == null ? Map.of("name", "测试") : Map.of("name", "测试", "scopes", scopes);
        Reply reply = post("/admin/users/" + robot + "/api-keys", admin, body);
        assertEquals(200, reply.status(), reply.body());
        return reply.data().get("secret").asString();
    }

    private JsonNode call(String key, String tool, Map<String, Object> arguments) throws Exception {
        JsonNode result = rpc(key, "tools/call", Map.of("name", tool, "arguments", arguments)).get("result");
        String text = result.get("content").get(0).get("text").asString();
        assertFalse(result.path("isError").asBoolean(false), text);
        return json.readTree(text);
    }

    private String error(String key, String tool, Map<String, Object> arguments) throws Exception {
        JsonNode result = rpc(key, "tools/call", Map.of("name", tool, "arguments", arguments)).get("result");
        String text = result.get("content").get(0).get("text").asString();
        assertTrue(result.path("isError").asBoolean(false), text);
        return text;
    }

    private JsonNode rpc(String key, String method, Map<String, Object> params) throws Exception {
        Reply reply = mcp("Bearer " + key, method, params);
        assertEquals(200, reply.status(), reply.body());
        return reply.data();
    }

    private Reply mcp(String authorization, String method, Map<String, Object> params) throws Exception {
        return send(request("/mcp", authorization)
                .header("Content-Type", "application/json")
                .header("Accept", "application/json, text/event-stream")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(
                        Map.of("jsonrpc", "2.0", "id", 1, "method", method, "params", params)))));
    }
}
