package moon.yukiss.service;

import moon.yukiss.common.BusinessException;
import moon.yukiss.support.MutableClock;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RateLimiterTest {
    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-25T00:00:00Z"));
    private final RateLimiter limiter = new RateLimiter(clock);

    @Test
    void blocksAfterTheLimitAndRecoversWhenTheWindowEnds() {
        for (int i = 0; i < 10; i++) {
            limiter.check(RateLimiter.Rule.COMMENT, 7);
        }
        clock.advance(Duration.ofSeconds(20));

        BusinessException blocked = assertThrows(BusinessException.class, () -> limiter.check(RateLimiter.Rule.COMMENT, 7));
        assertEquals(429, blocked.getStatus().value());
        assertEquals("操作太频繁了，请 40 秒后再试", blocked.getMessage());

        // 别人、别的动作互不影响
        assertDoesNotThrow(() -> limiter.check(RateLimiter.Rule.COMMENT, 8));
        assertDoesNotThrow(() -> limiter.check(RateLimiter.Rule.UPLOAD, 7));

        clock.advance(Duration.ofSeconds(40));
        assertDoesNotThrow(() -> limiter.check(RateLimiter.Rule.COMMENT, 7));
    }
}
