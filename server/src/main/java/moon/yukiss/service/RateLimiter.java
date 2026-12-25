package moon.yukiss.service;

import moon.yukiss.common.BusinessException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 按“动作 + 访客”计数的频率限制，每个时间窗口内最多允许固定次数。
 * 数据保存在内存中，重启后清空；多实例部署需要换成 Redis 等共享存储。
 */
@Service
public class RateLimiter {
    public enum Rule {
        REGISTER(5, Duration.ofHours(1)),
        LOGIN(30, Duration.ofMinutes(15)),
        RESET_PASSWORD(10, Duration.ofHours(1)),
        COMMENT(10, Duration.ofMinutes(1)),
        ARTICLE_CREATE(20, Duration.ofHours(1)),
        /** 编辑器会自动保存草稿，需要留足余量 */
        ARTICLE_UPDATE(60, Duration.ofMinutes(1)),
        UPLOAD(60, Duration.ofMinutes(10)),
        API_KEY(120, Duration.ofMinutes(1));

        final int limit;
        final Duration window;

        Rule(int limit, Duration window) {
            this.limit = limit;
            this.window = window;
        }
    }

    private static final int CLEANUP_THRESHOLD = 10_000;

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final Clock clock;

    @Autowired
    public RateLimiter() {
        this(Clock.systemUTC());
    }

    public RateLimiter(Clock clock) {
        this.clock = clock;
    }

    /** 超过次数时抛出 429 */
    public void check(Rule rule, Object visitor) {
        Instant now = clock.instant();
        if (windows.size() > CLEANUP_THRESHOLD) {
            windows.values().removeIf(window -> !now.isBefore(window.resetAt()));
        }
        Window window = windows.compute(rule + "|" + visitor, (key, current) ->
                current == null || !now.isBefore(current.resetAt())
                        ? new Window(1, now.plus(rule.window))
                        : new Window(current.count() + 1, current.resetAt()));
        if (window.count() > rule.limit) {
            throw BusinessException.tooManyRequests("操作太频繁了，请 " + waitText(Duration.between(now, window.resetAt())) + "后再试");
        }
    }

    private static String waitText(Duration wait) {
        long seconds = Math.max(1, wait.toSeconds());
        return seconds < 60 ? seconds + " 秒" : (seconds + 59) / 60 + " 分钟";
    }

    private record Window(int count, Instant resetAt) {
    }
}
