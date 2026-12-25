package moon.yukiss.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/** 站点外观。值为空时前端使用自带的默认图和文字。 */
@Data
public class SiteSettings {
    @Size(max = 60, message = "一句话介绍不能超过 60 个字符")
    private String tagline;
    /** 首页封面：白天、夜里 */
    private String coverLight;
    private String coverDark;
    private String notFoundImage;
    private String emptyImage;
    private String loginImage;
    private boolean snow = true;
}
