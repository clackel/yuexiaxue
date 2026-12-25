package moon.yukiss.service;

import moon.yukiss.common.BusinessException;
import moon.yukiss.utils.Tokens;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 一次性上传地址：AI 通过 MCP 拿到地址后由程序直接传图，图片内容不经过模型。
 * 只保存在内存中，10 分钟有效；服务重启后重新获取即可。
 */
@Service
public class UploadLinkService {
    public static final Duration TTL = Duration.ofMinutes(10);

    private final Map<String, Link> links = new ConcurrentHashMap<>();
    private final Clock clock;

    @Autowired
    public UploadLinkService() {
        this(Clock.systemUTC());
    }

    public UploadLinkService(Clock clock) {
        this.clock = clock;
    }

    public String create(Integer userId) {
        Instant now = clock.instant();
        links.values().removeIf(link -> !now.isBefore(link.expiresAt()));
        String token = Tokens.random();
        links.put(Tokens.hash(token), new Link(userId, now.plus(TTL)));
        return token;
    }

    /** 取出后立即作废，返回申请这个地址的用户 */
    public Integer consume(String token) {
        Link link = links.remove(Tokens.hash(token));
        if (link == null || !clock.instant().isBefore(link.expiresAt())) {
            throw BusinessException.notFound("上传地址已失效，请重新获取");
        }
        return link.userId();
    }

    private record Link(Integer userId, Instant expiresAt) {
    }
}
