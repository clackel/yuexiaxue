package moon.yukiss.utils;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtUtilsTest {
    private final JwtUtils jwtUtils = new JwtUtils("test-secret", 12);

    @Test
    void tokenCarriesIssuedAtInSeconds() {
        long before = System.currentTimeMillis() / 1000;
        String token = jwtUtils.genToken(Map.of("id", 7, "username", "friend"));
        long after = System.currentTimeMillis() / 1000;

        Map<String, Object> claims = jwtUtils.parseToken(token);

        assertEquals(7, ((Number) claims.get("id")).intValue());
        assertEquals("friend", claims.get("username"));
        Number issuedAt = assertInstanceOf(Number.class, claims.get(JwtUtils.ISSUED_AT_CLAIM));
        assertTrue(issuedAt.longValue() >= before && issuedAt.longValue() <= after);
    }

    @Test
    void renewsOnlyAfterTheFirstDay() {
        JwtUtils monthly = new JwtUtils("test-secret", 720);
        long now = System.currentTimeMillis();
        long twoDays = 2 * 24 * 3600 * 1000L;

        assertFalse(monthly.shouldRenew(monthly.parse(monthly.genToken(Map.of("id", 7)))));
        assertTrue(monthly.shouldRenew(monthly.parse(monthly.genToken(Map.of("id", 7), now - twoDays))));
        // 升级前签发的 12 小时 token 同样会换成长期的
        assertTrue(monthly.shouldRenew(monthly.parse(jwtUtils.genToken(Map.of("id", 7)))));
    }

    @Test
    void missingSecretNeverFallsBackToAKnownValue() {
        String token = new JwtUtils("", 720).genToken(Map.of("id", 7));

        assertThrows(RuntimeException.class, () -> new JwtUtils("", 720).parse(token));
        assertThrows(RuntimeException.class, () -> new JwtUtils("yukiss-dev-secret-change-me", 720).parse(token));
    }
}
