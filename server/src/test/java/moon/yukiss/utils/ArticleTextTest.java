package moon.yukiss.utils;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArticleTextTest {
    @Test
    void plainTextDropsMarkdownButKeepsWords() {
        String markdown = """
                # 标题不进摘要

                今天画了**一只**_小鱼_，见 [这里](https://example.com/a)。
                ![配图](/uploads/a.png)

                > 引用一句
                - 第一条
                2. 第二条

                | 列一 | 列二 |
                | --- | --- |
                | snake_case 不动 | `code` |

                ```js
                const hidden = 1
                ```
                """;

        assertEquals("今天画了一只小鱼，见 这里。 引用一句 第一条 第二条 列一 列二 snake_case 不动 code", ArticleText.plain(markdown));
        assertEquals("", ArticleText.plain(null));
    }

    @Test
    void longExcerptIsCutWithoutBreakingEmoji() {
        String excerpt = ArticleText.excerpt("🐟".repeat(300));

        assertEquals("🐟".repeat(200) + "…", excerpt);
        assertEquals("短文", ArticleText.excerpt("短文"));
    }

    @Test
    void findsImagesInOrderAndIgnoresCodeAndUnsafeAddresses() {
        String markdown = """
                ![一](/uploads/a.png "标题")
                ![](https://example.com/b.jpg)
                ![脚本](javascript:alert)
                `![行内代码](/uploads/c.png)`
                ```
                ![代码块](/uploads/d.png)
                ```
                """;

        assertEquals(List.of(
                new ArticleText.Image("/uploads/a.png", "一"),
                new ArticleText.Image("https://example.com/b.jpg", "")
        ), ArticleText.images(markdown));
    }

    @Test
    void readingTimeIsAtLeastOneMinute() {
        assertEquals(1, ArticleText.readMinutes(""));
        assertEquals(3, ArticleText.readMinutes("字".repeat(1200)));
        assertTrue(ArticleText.readMinutes("字".repeat(50000)) > 100);
    }
}
