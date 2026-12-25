package moon.yukiss.utils;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 从 Markdown 正文提取列表页和分享预览需要的内容：纯文本摘要、阅读时间、图片。 */
public final class ArticleText {
    public static final int EXCERPT_LENGTH = 200;
    private static final int CHARS_PER_MINUTE = 400;
    private static final int MAX_URL_LENGTH = 500;
    private static final int MAX_ALT_LENGTH = 200;

    private static final Pattern CODE_BLOCK = Pattern.compile("(?ms)^\\s{0,3}(```+|~~~+).*?(?:^\\s{0,3}\\1[`~]*\\s*$|\\z)");
    private static final Pattern INLINE_CODE = Pattern.compile("`[^`\\n]+`");
    private static final Pattern IMAGE = Pattern.compile("!\\[([^\\]]*)]\\(\\s*<?([^)\\s>]+)>?(?:\\s+[\"'][^)]*)?\\s*\\)");
    private static final Pattern LINK = Pattern.compile("\\[([^\\]]*)]\\([^)]*\\)");
    private static final Pattern HEADING = Pattern.compile("(?m)^\\s{0,3}#{1,6}\\s+.*$");
    private static final Pattern LINE_MARK = Pattern.compile("(?m)^\\s*(?:>\\s?|[-+*]\\s+|\\d+[.)]\\s+|\\|?[\\s:|-]{3,}\\|?\\s*$)+");
    private static final Pattern EMPHASIS = Pattern.compile("\\*{1,3}|_{2,3}|~~|`|(?<![\\p{L}\\p{N}])_|_(?![\\p{L}\\p{N}])|\\|");

    private ArticleText() {
    }

    public record Image(String url, String alt) {
    }

    /** 正文中的图片，按出现顺序；代码块里的不算 */
    public static List<Image> images(String markdown) {
        List<Image> images = new ArrayList<>();
        Matcher matcher = IMAGE.matcher(withoutCode(markdown));
        while (matcher.find()) {
            String url = matcher.group(2);
            if (url.length() <= MAX_URL_LENGTH && (url.startsWith("/uploads/") || url.matches("(?i)https?://.+"))) {
                images.add(new Image(url, truncate(matcher.group(1).trim(), MAX_ALT_LENGTH)));
            }
        }
        return images;
    }

    /** 去掉标题、图片和 Markdown 记号后的正文 */
    public static String plain(String markdown) {
        String text = CODE_BLOCK.matcher(markdown == null ? "" : markdown).replaceAll(" ");
        text = IMAGE.matcher(text).replaceAll(" ");
        text = LINK.matcher(text).replaceAll("$1");
        text = HEADING.matcher(text).replaceAll(" ");
        text = LINE_MARK.matcher(text).replaceAll(" ");
        text = EMPHASIS.matcher(text).replaceAll("");
        return text.replaceAll("\\s+", " ").trim();
    }

    public static String excerpt(String plain) {
        String shortened = truncate(plain, EXCERPT_LENGTH);
        return shortened.length() < plain.length() ? shortened + "…" : plain;
    }

    public static int readMinutes(String plain) {
        return Math.max(1, Math.round((float) plain.length() / CHARS_PER_MINUTE));
    }

    /** 按字符截断，不会把一个表情符号切成两半 */
    public static String truncate(String text, int maxLength) {
        if (text.codePointCount(0, text.length()) <= maxLength) {
            return text;
        }
        return text.substring(0, text.offsetByCodePoints(0, maxLength)).stripTrailing();
    }

    private static String withoutCode(String markdown) {
        String text = CODE_BLOCK.matcher(markdown == null ? "" : markdown).replaceAll(" ");
        return INLINE_CODE.matcher(text).replaceAll(" ");
    }
}
