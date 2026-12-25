package moon.yukiss.integration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 连真实 MySQL、走真实 HTTP 的测试。每个用例开始前会清空所有表，
 * 所以必须用 BLOG_TEST_DB_URL 指定一个专用的库；没设置时整类跳过。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@EnabledIfEnvironmentVariable(named = "BLOG_TEST_DB_URL", matches = ".+")
abstract class IntegrationTest {
    static final String PASSWORD = "secret123";
    static final Path WORK = tempDirectory();
    private static final AtomicInteger IP = new AtomicInteger();

    final ObjectMapper json = new ObjectMapper();
    private final HttpClient http = HttpClient.newHttpClient();

    @LocalServerPort
    int port;
    @Autowired
    JdbcTemplate jdbc;

    String clientIp;
    String admin;

    record Reply(int status, String body, JsonNode data, HttpResponse<String> response) {
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("BLOG_TEST_DB_URL"));
        registry.add("spring.datasource.username", () -> System.getenv().getOrDefault("BLOG_TEST_DB_USERNAME", "root"));
        registry.add("spring.datasource.password", () -> System.getenv().getOrDefault("BLOG_TEST_DB_PASSWORD", ""));
        registry.add("app.admin.usernames", () -> "boss");
        registry.add("app.jwt.secret", () -> "integration-test");
        registry.add("app.upload.dir", () -> WORK.resolve("uploads").toString());
        registry.add("app.site.url", () -> "https://blog.example.com");
        registry.add("app.site.api-url", () -> "https://blog.example.com/api");
        registry.add("app.site.index-file", () -> WORK.resolve("index.html").toString());
    }

    @BeforeEach
    void startWithAnEmptySite() throws Exception {
        List<String> tables = jdbc.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name <> 'flyway_schema_history'",
                String.class);
        jdbc.execute((Connection connection) -> {
            try (var statement = connection.createStatement()) {
                statement.execute("SET FOREIGN_KEY_CHECKS = 0");
                for (String table : tables) {
                    statement.execute("TRUNCATE TABLE `" + table + "`");
                }
                statement.execute("SET FOREIGN_KEY_CHECKS = 1");
            }
            return null;
        });
        // 频率限制按 IP 计算，每个用例换一个
        clientIp = "203.0.113." + IP.incrementAndGet();
        Files.writeString(WORK.resolve("index.html"), """
                <!doctype html><html><head>
                    <!--share:start--><title>月下雪</title><!--share:end-->
                </head><body><div id="app"></div></body></html>
                """);
        assertEquals(200, post("/user/register", null, Map.of("username", "boss", "password", PASSWORD, "nickname", "站长")).status());
        admin = login("boss");
    }

    String login(String username) throws Exception {
        Reply reply = post("/user/login", null, Map.of("username", username, "password", PASSWORD));
        assertEquals(200, reply.status(), reply.body());
        return reply.data().get("token").asString();
    }

    /** 用邀请码注册一个普通读者并登录 */
    String newReader(String username) throws Exception {
        String code = post("/admin/invites", admin, Map.of("note", "测试", "days", 7)).data().get("code").asString();
        Reply reply = post("/user/register", null, Map.of("username", username, "password", PASSWORD, "inviteCode", code));
        assertEquals(200, reply.status(), reply.body());
        return login(username);
    }

    int publish(String token, String title, String content, String... tags) throws Exception {
        Reply reply = post("/articles", token, Map.of("title", title, "content", content, "tags", List.of(tags)));
        assertEquals(200, reply.status(), reply.body());
        return reply.data().get("id").asInt();
    }

    int userId(String username) {
        return jdbc.queryForObject("SELECT id FROM user WHERE username = ?", Integer.class, username);
    }

    Reply get(String path, String token) throws Exception {
        return send(request(path, token).GET());
    }

    Reply delete(String path, String token) throws Exception {
        return send(request(path, token).DELETE());
    }

    Reply post(String path, String token, Object body) throws Exception {
        return send(request(path, token).header("Content-Type", "application/json").POST(jsonBody(body)));
    }

    Reply put(String path, String token, Object body) throws Exception {
        return send(request(path, token).header("Content-Type", "application/json").PUT(jsonBody(body)));
    }

    HttpRequest.Builder request(String path, String token) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .header("X-Forwarded-For", clientIp)
                .header("User-Agent", "Mozilla/5.0 (Macintosh) Safari/605.1");
        return token == null ? builder : builder.header("Authorization", token);
    }

    Reply send(HttpRequest.Builder builder) throws IOException, InterruptedException {
        HttpResponse<String> response = http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        String type = response.headers().firstValue("Content-Type").orElse("");
        JsonNode root = type.contains("json") && !response.body().isEmpty() ? json.readTree(response.body()) : null;
        JsonNode data = root == null ? null : root.has("data") ? root.get("data") : root;
        return new Reply(response.statusCode(), response.body(), data, response);
    }

    private HttpRequest.BodyPublisher jsonBody(Object body) {
        return HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body));
    }

    private static Path tempDirectory() {
        try {
            Path directory = Files.createTempDirectory("yuexiaxue-test");
            directory.toFile().deleteOnExit();
            return directory;
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
