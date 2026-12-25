package moon.yukiss.service;

import jakarta.annotation.PreDestroy;
import moon.yukiss.mapper.ArticleMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.LongAdder;
import java.util.regex.Pattern;

/**
 * 文章浏览量：同一访客 30 分钟内重复打开只算一次，搜索引擎等程序不计。
 * 先在内存中累计，再由定时任务批量写入 article.view_count，避免每次打开文章都写库。
 * 计数保存在内存中，进程异常退出时最多丢失一个刷新周期内的浏览量；多实例部署时各实例分别累计后相加。
 */
@Service
public class ArticleViewService {
    private static final Logger log = LoggerFactory.getLogger(ArticleViewService.class);

    static final Duration REPEAT_INTERVAL = Duration.ofMinutes(30);
    private static final int CLEANUP_THRESHOLD = 10_000;
    private static final Pattern PROGRAM = Pattern.compile(
            "bot|crawl|spider|slurp|preview|fetch|monitor|curl|wget|python|java/|okhttp|go-http|node|axios|headless",
            Pattern.CASE_INSENSITIVE
    );

    private final ArticleMapper articleMapper;
    private final Clock clock;
    private final ConcurrentHashMap<Integer, LongAdder> pending = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Instant> recentVisits = new ConcurrentHashMap<>();

    @Autowired
    public ArticleViewService(ArticleMapper articleMapper) {
        this(articleMapper, Clock.systemUTC());
    }

    ArticleViewService(ArticleMapper articleMapper, Clock clock) {
        this.articleMapper = articleMapper;
        this.clock = clock;
    }

    /** 记录一次浏览，返回是否计入 */
    public boolean record(Integer articleId, String clientIp, String userAgent) {
        if (articleId == null || userAgent == null || userAgent.isBlank() || PROGRAM.matcher(userAgent).find()) {
            return false;
        }
        Instant now = clock.instant();
        if (recentVisits.size() > CLEANUP_THRESHOLD) {
            recentVisits.values().removeIf(visitedAt -> !now.isBefore(visitedAt.plus(REPEAT_INTERVAL)));
        }
        AtomicBoolean counted = new AtomicBoolean();
        recentVisits.compute(articleId + "|" + clientIp + "|" + userAgent.hashCode(), (key, visitedAt) -> {
            if (visitedAt != null && now.isBefore(visitedAt.plus(REPEAT_INTERVAL))) {
                return visitedAt;
            }
            counted.set(true);
            return now;
        });
        if (counted.get()) {
            pending.computeIfAbsent(articleId, id -> new LongAdder()).increment();
        }
        return counted.get();
    }

    /** 尚未写入数据库的浏览量，用于展示时补齐 */
    public long pendingCount(Integer articleId) {
        LongAdder adder = articleId == null ? null : pending.get(articleId);
        return adder == null ? 0 : adder.sum();
    }

    /** 把累计的浏览量写入数据库；sumThenReset 保证刷新期间的新增浏览不会丢失 */
    @Scheduled(fixedDelayString = "${app.view-count.flush-interval-ms:10000}")
    @PreDestroy
    public void flush() {
        for (Map.Entry<Integer, LongAdder> entry : pending.entrySet()) {
            long delta = entry.getValue().sumThenReset();
            if (delta <= 0) {
                continue;
            }
            try {
                articleMapper.addViewCount(entry.getKey(), delta);
            } catch (RuntimeException ex) {
                // 写入失败时把计数加回去，下个周期重试
                entry.getValue().add(delta);
                log.warn("写入文章 {} 的浏览量失败，将在下个周期重试", entry.getKey(), ex);
            }
        }
    }
}
