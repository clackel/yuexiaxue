package moon.yukiss.entity;

import lombok.Data;

import java.util.Date;

@Data
public class Notification {
    public static final String TYPE_COMMENT = "comment";
    public static final String TYPE_REPLY = "reply";
    public static final String TYPE_ARTICLE_LIKE = "article_like";
    public static final String TYPE_COMMENT_LIKE = "comment_like";
    public static final String TYPE_FOLLOW = "follow";
    public static final String TYPE_MENTION = "mention";
    /** AI 账号写好了草稿，等主人确认 */
    public static final String TYPE_AI_DRAFT = "ai_draft";

    private Integer id;
    private String type;
    private Integer actorId;
    private String actorNickname;
    private String actorAvatar;
    private Boolean actorDeleted;
    private Integer articleId;
    private String articleTitle;
    private Integer commentId;
    /** 评论 / 回复 / 评论点赞时为对应评论内容 */
    private String commentContent;
    private Boolean read;
    private Date createTime;
}
