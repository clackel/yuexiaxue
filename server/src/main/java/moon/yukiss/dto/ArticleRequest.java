package moon.yukiss.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.Date;
import java.util.List;

@Data
public class ArticleRequest {
    @NotBlank(message = "请填写文章标题")
    @Size(max = 80, message = "文章标题不能超过 80 个字符")
    private String title;

    /** 发布时必填，草稿可以为空（在 service 中校验） */
    @Size(max = 50000, message = "文章正文不能超过 50000 个字符")
    private String content;

    /** published（默认）或 draft */
    private String status;

    @Size(max = 5, message = "每篇文章最多 5 个标签")
    private List<String> tags;

    /** 修改时不传表示保持不变，传空字符串表示清空、改回自动摘要 */
    @Size(max = 200, message = "摘要不能超过 200 个字符")
    private String excerpt;

    /** 修改时不传表示保持不变，传空字符串表示清空、改用正文第一张图 */
    @Size(max = 255, message = "封面地址不能超过 255 个字符")
    private String cover;

    /** 选填：开始编辑时文章的 updateTime。与当前不一致说明在别处改过，返回 409 而不是覆盖 */
    private Date baseUpdateTime;
}
