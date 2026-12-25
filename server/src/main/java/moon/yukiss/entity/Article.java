package moon.yukiss.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import moon.yukiss.dto.ArticleLink;

import java.util.Arrays;
import java.util.Date;
import java.util.List;

@Data
public class Article {
    public static final String STATUS_PUBLISHED = "published";
    public static final String STATUS_DRAFT = "draft";

    private Integer id;
    private Integer authorId;
    private String title;
    /** published 或 draft，草稿仅作者和（AI 账号的）主人可见 */
    private String status;
    private Date createTime;
    private Date updateTime;
    private Date lastCommentTime;
    private String authorNickname;
    private String authorAvatar;
    /** 作者已注销时为 true，此时昵称显示为“已注销用户”且不返回头像 */
    private Boolean authorDeleted;
    private Integer likeCount;
    private Integer commentCount;
    private Integer bookmarkCount;
    private Integer viewCount;
    private Boolean likedByMe;
    private Boolean bookmarkedByMe;
    /** 作者用户名，用于评论区 @ 提及；作者已注销时为 null */
    private String authorUsername;
    /** 作者填写的摘要，没填时取正文开头 */
    private String excerpt;
    /** 作者选的封面，没选时取正文第一张图；都没有时为 null */
    private ArticleImage cover;
    private Integer imageCount;
    private Integer readMinutes;

    // ---- 以下只在详情接口返回，列表里没有 ----

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String content;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<ArticleImage> images;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private ArticleLink previous;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private ArticleLink next;
    /** 作者自己填的摘要和封面，编辑时用来区分“没填” */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String customExcerpt;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String customCover;
    /** 当前用户能否修改、删除这篇文章 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Boolean canEdit;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Boolean canDelete;

    @JsonIgnore
    private String autoExcerpt;
    /** 作者是 AI 账号时，它的主人 */
    @JsonIgnore
    private Integer authorOwnerId;
    /** 查询时由 GROUP_CONCAT 拼接的标签，逗号分隔；标签本身不允许包含逗号 */
    @JsonIgnore
    private String tagNames;

    @JsonProperty("tags")
    public List<String> getTags() {
        if (tagNames == null || tagNames.isBlank()) {
            return List.of();
        }
        return Arrays.asList(tagNames.split(","));
    }

    @JsonIgnore
    public boolean isDraft() {
        return STATUS_DRAFT.equals(status);
    }

    /** 作者本人，或 AI 作者的主人 */
    public boolean isManagedBy(Integer userId) {
        return userId != null && (userId.equals(authorId) || userId.equals(authorOwnerId));
    }

    /** 草稿对其他人表现为不存在 */
    public boolean isVisibleTo(Integer userId) {
        return !isDraft() || isManagedBy(userId);
    }
}
