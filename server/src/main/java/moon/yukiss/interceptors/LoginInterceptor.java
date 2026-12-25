package moon.yukiss.interceptors;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import moon.yukiss.common.ApiScope;
import moon.yukiss.common.BusinessException;
import moon.yukiss.mapper.UserMapper;
import moon.yukiss.service.ApiKeyService;
import moon.yukiss.service.RateLimiter;
import moon.yukiss.utils.CurrentUser;
import moon.yukiss.utils.JwtUtils;
import moon.yukiss.utils.ThreadLocalUtil;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Map;

/**
 * 识别当前用户。支持两种凭据，都放在 Authorization 请求头：
 * 网页登录的 token（直接放，不带 Bearer 前缀）和 AI 密钥（Bearer yxx_...）。
 */
@Component
public class LoginInterceptor implements HandlerInterceptor {
    /** 登录有效期自动延长时，新 token 放在这个响应头里 */
    public static final String RENEWED_TOKEN_HEADER = "X-Renewed-Token";
    public static final String MCP_PATH = "/mcp";
    private static final String BEARER = "Bearer ";

    private final JwtUtils jwtUtils;
    private final UserMapper userMapper;
    private final ApiKeyService apiKeyService;
    private final RateLimiter rateLimiter;

    public LoginInterceptor(JwtUtils jwtUtils, UserMapper userMapper, ApiKeyService apiKeyService, RateLimiter rateLimiter) {
        this.jwtUtils = jwtUtils;
        this.userMapper = userMapper;
        this.apiKeyService = apiKeyService;
        this.rateLimiter = rateLimiter;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        ThreadLocalUtil.remove();
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        String credential = readCredential(request);
        String path = request.getRequestURI();

        if (credential != null && credential.startsWith(ApiKeyService.PREFIX)) {
            authenticateApiKey(credential, request.getMethod(), path, response);
            return true;
        }
        if (MCP_PATH.equals(path)) {
            throw unauthorizedMcp(response);
        }

        Map<String, Object> claims = resolveActiveClaims(credential, response);
        if (claims != null) {
            ThreadLocalUtil.set(claims);
        } else if (!isPublicRead(request.getMethod(), path)) {
            throw BusinessException.unauthorized("登录状态无效，请重新登录");
        }
        // 公开读取：token 无效或已失效时按匿名访问处理
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        ThreadLocalUtil.remove();
    }

    private String readCredential(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || header.isBlank()) {
            return null;
        }
        return header.regionMatches(true, 0, BEARER, 0, BEARER.length()) ? header.substring(BEARER.length()).trim() : header.trim();
    }

    private void authenticateApiKey(String secret, String method, String path, HttpServletResponse response) {
        Map<String, Object> claims = apiKeyService.authenticate(secret);
        if (claims == null) {
            if (MCP_PATH.equals(path)) {
                throw unauthorizedMcp(response);
            }
            throw BusinessException.unauthorized("密钥无效或已撤销");
        }
        rateLimiter.check(RateLimiter.Rule.API_KEY, claims.get(CurrentUser.API_KEY_ID));
        ThreadLocalUtil.set(claims);
        if (MCP_PATH.equals(path)) {
            // 各工具自己检查权限
            return;
        }
        ApiScope scope = ApiKeyRules.requiredScope(method, path);
        if (scope == null) {
            throw BusinessException.forbidden("密钥不能访问这个接口");
        }
        CurrentUser.requireScope(scope);
    }

    private BusinessException unauthorizedMcp(HttpServletResponse response) {
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        return BusinessException.unauthorized("需要有效的密钥：Authorization: Bearer yxx_...");
    }

    /**
     * 校验签名与过期时间，并确认账号未注销、未停用、token 签发后未修改过密码。
     * 任一条件不满足返回 null。快到期的 token 会顺便换一个新的。
     */
    private Map<String, Object> resolveActiveClaims(String token, HttpServletResponse response) {
        if (token == null) {
            return null;
        }
        // 新 token 的签发时间取检查之前的时刻：如果恰好同时改了密码，它也会一起失效
        long checkedAt = System.currentTimeMillis();
        JwtUtils.ParsedToken parsed;
        try {
            parsed = jwtUtils.parse(token);
        } catch (RuntimeException ex) {
            return null;
        }
        Map<String, Object> claims = parsed.claims();
        if (!(claims.get("id") instanceof Number id)
                || !(claims.get(JwtUtils.ISSUED_AT_CLAIM) instanceof Number issuedAt)
                || !userMapper.isTokenActive(id.intValue(), issuedAt.longValue())) {
            return null;
        }
        if (jwtUtils.shouldRenew(parsed)) {
            response.setHeader(RENEWED_TOKEN_HEADER, jwtUtils.genToken(claims, checkedAt));
        }
        return claims;
    }

    private boolean isPublicRead(String method, String path) {
        if (!"GET".equalsIgnoreCase(method) && !"HEAD".equalsIgnoreCase(method)) {
            return false;
        }
        if (path.startsWith("/articles/")) {
            return !path.equals("/articles/mine") && !path.equals("/articles/pending");
        }
        return path.equals("/comment/list") || path.equals("/gallery") || path.matches("^/users/\\d+$");
    }
}
