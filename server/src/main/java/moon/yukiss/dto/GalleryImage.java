package moon.yukiss.dto;

import lombok.Data;

import java.util.Date;

/** 画廊中的一张图，以及它所在的文章 */
@Data
public class GalleryImage {
    private String url;
    private Integer width;
    private Integer height;
    private String alt;
    private Integer articleId;
    private String articleTitle;
    private Date createTime;
}
