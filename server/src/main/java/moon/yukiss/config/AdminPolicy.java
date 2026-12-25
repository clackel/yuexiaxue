package moon.yukiss.config;

import moon.yukiss.common.BusinessException;
import moon.yukiss.utils.CurrentUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/** 管理员由服务器配置 BLOG_ADMIN_USERNAMES 指定，不能在网站上授予。 */
@Component
public class AdminPolicy {
    private final Set<String> usernames;

    public AdminPolicy(@Value("${app.admin.usernames:}") String usernames) {
        this.usernames = Arrays.stream(usernames.split(","))
                .map(name -> name.trim().toLowerCase(Locale.ROOT))
                .filter(name -> !name.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }

    public boolean isAdmin(String username) {
        return username != null && usernames.contains(username.toLowerCase(Locale.ROOT));
    }

    /** AI 密钥永远不算管理员 */
    public boolean isCurrentAdmin() {
        return CurrentUser.apiKeyIdOrNull() == null && isAdmin(CurrentUser.usernameOrNull());
    }

    public void requireAdmin() {
        CurrentUser.requireId();
        if (!isCurrentAdmin()) {
            throw BusinessException.forbidden("只有管理员可以访问");
        }
    }
}
