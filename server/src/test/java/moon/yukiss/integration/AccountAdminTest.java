package moon.yukiss.integration;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 管理后台和账号安全 */
class AccountAdminTest extends IntegrationTest {
    @Test
    void onlyAdminsCanOpenTheBackOffice() throws Exception {
        String reader = newReader("reader");
        for (String path : List.of("/admin/users", "/admin/invites", "/admin/api-keys", "/admin/audit")) {
            assertEquals(401, get(path, null).status(), path);
            assertEquals(403, get(path, reader).status(), path);
            assertEquals(200, get(path, admin).status(), path);
        }
        assertTrue(get("/user/me", admin).data().get("admin").asBoolean());
        assertFalse(get("/user/me", reader).data().get("admin").asBoolean());
    }

    @Test
    void disabledAccountsAreLockedOutImmediately() throws Exception {
        String reader = newReader("reader");
        int id = userId("reader");

        assertEquals(200, post("/admin/users/" + id + "/disable", admin, Map.of()).status());

        assertEquals(401, get("/user/me", reader).status());
        assertEquals(403, post("/user/login", null, Map.of("username", "reader", "password", PASSWORD)).status());
        // 密码不对时不透露账号已停用
        assertEquals(400, post("/user/login", null, Map.of("username", "reader", "password", "wrong-pass1")).status());

        assertEquals(200, post("/admin/users/" + id + "/enable", admin, Map.of()).status());
        login("reader");
        assertEquals(400, post("/admin/users/" + userId("boss") + "/disable", admin, Map.of()).status());
    }

    @Test
    void resetLinkWorksOnceAndSignsOutOtherDevices() throws Exception {
        String reader = newReader("reader");
        // 登录凭证的签发时间精确到秒
        Thread.sleep(1100);
        String path = "/admin/users/" + userId("reader") + "/reset-link";
        String replaced = post(path, admin, Map.of()).data().get("token").asString();
        String token = post(path, admin, Map.of()).data().get("token").asString();

        assertEquals(400, post("/user/reset-password", null, Map.of("token", replaced, "newPassword", "brand-new1")).status());
        assertEquals(400, post("/user/reset-password", null, Map.of("token", token, "newPassword", "short")).status());
        assertEquals(200, post("/user/reset-password", null, Map.of("token", token, "newPassword", "brand-new1")).status());
        assertEquals(400, post("/user/reset-password", null, Map.of("token", token, "newPassword", "another-1")).status());

        assertEquals(401, get("/user/me", reader).status());
        assertEquals(200, post("/user/login", null, Map.of("username", "reader", "password", "brand-new1")).status());
        assertFalse(jdbc.queryForList("SELECT token_hash FROM password_reset", String.class).contains(token));
    }

    @Test
    void siteLookIsPublicButOnlyAcceptsUploadedPictures() throws Exception {
        Map<String, Object> settings = Map.of("tagline", "写点日常", "snow", false,
                "coverLight", "/uploads/11111111-1111-1111-1111-111111111111.png");
        assertEquals(200, put("/admin/site", admin, settings).status());
        assertEquals(400, put("/admin/site", admin, Map.of("coverDark", "https://example.com/x.png")).status());

        var site = get("/site", null).data();
        assertEquals("写点日常", site.get("tagline").asString());
        assertFalse(site.get("snow").asBoolean());
        assertEquals("/uploads/11111111-1111-1111-1111-111111111111.png", site.get("coverLight").asString());
    }

    @Test
    void adminActionsLeaveARecordWithoutSecrets() throws Exception {
        newReader("reader");
        String token = post("/admin/users/" + userId("reader") + "/reset-link", admin, Map.of()).data().get("token").asString();

        Reply audit = get("/admin/audit", admin);

        assertTrue(audit.body().contains("user.reset_link"));
        assertTrue(audit.body().contains("invite.create"));
        assertFalse(audit.body().contains(token));
    }

    @Test
    void personalDataNeverAppearsInResponses() throws Exception {
        String reader = newReader("reader");
        jdbc.update("UPDATE user SET email = 'private@example.com' WHERE username = 'reader'");
        for (String path : List.of("/users/" + userId("reader"), "/admin/users", "/articles/page")) {
            Reply reply = get(path, admin);
            assertFalse(reply.body().contains("private@example.com"), path);
            assertFalse(reply.body().contains("password"), path);
        }
        assertFalse(get("/user/me", reader).body().contains("private@example.com"));
        // 公开主页不透露哪些账号是 AI
        assertFalse(get("/users/" + userId("reader"), null).body().contains("accountType"));
    }
}
