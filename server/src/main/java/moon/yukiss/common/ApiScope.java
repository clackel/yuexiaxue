package moon.yukiss.common;

import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** AI 密钥可以勾选的权限。网站登录的用户不受它限制。 */
public enum ApiScope {
    READ("阅读"),
    DRAFT("写草稿"),
    PUBLISH("发布文章"),
    DELETE("删除文章"),
    UPLOAD("上传图片"),
    COMMENT("评论"),
    PROFILE("修改资料");

    /** 新建密钥时默认勾选；发布、删除和改资料需要主人单独放开 */
    public static final List<ApiScope> DEFAULTS = List.of(READ, DRAFT, UPLOAD, COMMENT);

    private final String label;

    ApiScope(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public String code() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** 校验并去重；没有指定时使用默认权限 */
    public static Set<String> codes(Collection<String> values) {
        if (values == null) {
            values = DEFAULTS.stream().map(ApiScope::code).toList();
        }
        if (values.isEmpty()) {
            throw new BusinessException("请至少选择一项权限");
        }
        List<String> known = Arrays.stream(values()).map(ApiScope::code).toList();
        Set<String> result = new LinkedHashSet<>();
        for (String value : values) {
            if (value == null || !known.contains(value)) {
                throw new BusinessException("不支持的权限：" + value);
            }
            result.add(value);
        }
        return result;
    }
}
