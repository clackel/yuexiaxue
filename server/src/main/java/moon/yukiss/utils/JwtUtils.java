package moon.yukiss.utils;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.interfaces.DecodedJWT;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

@Component
public class JwtUtils {
    public static final String ISSUED_AT_CLAIM = "issuedAt";
    /** 用掉一天就换新的，经常访问的人不会突然掉线 */
    private static final Duration RENEW_AFTER = Duration.ofDays(1);
    private static final Logger log = LoggerFactory.getLogger(JwtUtils.class);

    private final Algorithm algorithm;
    private final Duration lifetime;

    public JwtUtils(
            @Value("${app.jwt.secret:}") String secret,
            @Value("${app.jwt.expiration-hours}") long expirationHours
    ) {
        String effectiveSecret = secret;
        if (secret == null || secret.isBlank()) {
            log.warn("没有配置 BLOG_JWT_SECRET，本次启动使用随机密钥，重启后所有人需要重新登录");
            effectiveSecret = Tokens.random();
        }
        this.algorithm = Algorithm.HMAC256(effectiveSecret);
        this.lifetime = Duration.ofHours(expirationHours);
    }

    public record ParsedToken(Map<String, Object> claims, Date expiresAt) {
    }

    public String genToken(Map<String, Object> claims) {
        return genToken(claims, System.currentTimeMillis());
    }

    public String genToken(Map<String, Object> claims, long issuedAtMillis) {
        // 签发时间（秒）用于与 password_updated_time 比较，改密码后旧 token 即失效
        Map<String, Object> payload = new HashMap<>(claims);
        payload.put(ISSUED_AT_CLAIM, issuedAtMillis / 1000);
        return JWT.create()
                .withClaim("claims", payload)
                .withExpiresAt(new Date(issuedAtMillis + lifetime.toMillis()))
                .sign(algorithm);
    }

    public ParsedToken parse(String token) {
        DecodedJWT decoded = JWT.require(algorithm).build().verify(token);
        return new ParsedToken(decoded.getClaim("claims").asMap(), decoded.getExpiresAt());
    }

    public Map<String, Object> parseToken(String token) {
        return parse(token).claims();
    }

    public boolean shouldRenew(ParsedToken token) {
        long remaining = token.expiresAt().getTime() - System.currentTimeMillis();
        return remaining < lifetime.minus(RENEW_AFTER).toMillis();
    }
}
