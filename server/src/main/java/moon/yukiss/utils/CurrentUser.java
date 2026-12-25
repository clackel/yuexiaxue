package moon.yukiss.utils;

import moon.yukiss.common.ApiScope;
import moon.yukiss.common.BusinessException;

import java.util.Map;
import java.util.Set;

/** 从 ThreadLocalUtil 中读取当前登录用户（由 LoginInterceptor 写入）。 */
public final class CurrentUser {
    /** 用 AI 密钥访问时才有这两项 */
    public static final String API_KEY_ID = "apiKeyId";
    public static final String SCOPES = "scopes";

    private CurrentUser() {
    }

    /** 未登录（或公开接口匿名访问）时返回 null */
    public static Integer idOrNull() {
        return intClaim("id");
    }

    public static Integer requireId() {
        Integer id = idOrNull();
        if (id == null) {
            throw BusinessException.unauthorized("请先登录");
        }
        return id;
    }

    public static String usernameOrNull() {
        Map<String, Object> claims = ThreadLocalUtil.get();
        return claims == null ? null : (String) claims.get("username");
    }

    /** 当前请求使用的 AI 密钥；网页登录时为 null */
    public static Integer apiKeyIdOrNull() {
        return intClaim(API_KEY_ID);
    }

    /** 网页登录的用户直接通过，AI 密钥必须勾选了对应权限 */
    public static void requireScope(ApiScope scope) {
        if (!hasScope(scope)) {
            throw BusinessException.forbidden("这把密钥没有「" + scope.label() + "」权限");
        }
    }

    public static boolean hasScope(ApiScope scope) {
        return apiKeyIdOrNull() == null
                || (ThreadLocalUtil.get().get(SCOPES) instanceof Set<?> scopes && scopes.contains(scope.code()));
    }

    private static Integer intClaim(String name) {
        Map<String, Object> claims = ThreadLocalUtil.get();
        return claims != null && claims.get(name) instanceof Number number ? number.intValue() : null;
    }
}
