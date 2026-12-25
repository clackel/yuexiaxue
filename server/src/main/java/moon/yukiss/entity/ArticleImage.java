package moon.yukiss.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

/** 文章里的图片。position 0 是封面，1 起是正文中的图。 */
@Data
public class ArticleImage {
    public static final int COVER_POSITION = 0;

    @JsonIgnore
    private Integer articleId;
    @JsonIgnore
    private Integer position;
    private String url;
    /** 外链图片没有尺寸 */
    private Integer width;
    private Integer height;
    private String alt;
}
