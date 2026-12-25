package moon.yukiss.interceptors;

import moon.yukiss.common.ApiScope;

import java.util.List;
import java.util.regex.Pattern;

/**
 * AI 密钥能访问哪些普通接口，以及各需要什么权限。没有列在这里的接口一律拒绝，
 * 例如改密码、注销、管理后台、点赞和关注。发布权限取决于内容，由 ArticleService 判断。
 */
final class ApiKeyRules {
    private record Rule(String method, Pattern path, ApiScope scope) {
    }

    private static final List<Rule> RULES = List.of(
            rule("GET", "/articles/.+", ApiScope.READ),
            rule("GET", "/gallery", ApiScope.READ),
            rule("GET", "/users/\\d+", ApiScope.READ),
            rule("GET", "/comment/list", ApiScope.READ),
            rule("GET", "/notifications(?:/unread-count)?", ApiScope.READ),
            rule("GET", "/user/me", ApiScope.READ),
            rule("POST", "/articles", ApiScope.DRAFT),
            rule("PUT", "/articles/\\d+", ApiScope.DRAFT),
            rule("DELETE", "/articles/\\d+", ApiScope.DELETE),
            rule("POST", "/upload", ApiScope.UPLOAD),
            rule("POST", "/comment/add", ApiScope.COMMENT),
            rule("PUT", "/comment/\\d+", ApiScope.COMMENT),
            rule("DELETE", "/comment/\\d+", ApiScope.COMMENT),
            rule("PUT", "/user/profile", ApiScope.PROFILE),
            rule("POST", "/user/updateAvatar", ApiScope.PROFILE)
    );

    private ApiKeyRules() {
    }

    /** 返回需要的权限；不允许用密钥访问时返回 null */
    static ApiScope requiredScope(String method, String path) {
        return RULES.stream()
                .filter(rule -> rule.method().equalsIgnoreCase(method) && rule.path().matcher(path).matches())
                .map(Rule::scope)
                .findFirst()
                .orElse(null);
    }

    private static Rule rule(String method, String path, ApiScope scope) {
        return new Rule(method, Pattern.compile(path), scope);
    }
}
