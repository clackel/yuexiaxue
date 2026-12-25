package moon.yukiss.service;

import moon.yukiss.common.PageResult;
import moon.yukiss.dto.ArticleRequest;
import moon.yukiss.dto.GalleryImage;
import moon.yukiss.dto.TagCount;
import moon.yukiss.entity.Article;

import java.util.List;

public interface ArticleService {
    /** scope 为 following 时只返回当前用户关注的作者的文章，需要登录 */
    PageResult<Article> page(Integer page, Integer pageSize, String keyword, String sort, String tag, String scope);

    List<Article> listMine();

    List<Article> listByAuthor(Integer authorId);

    /** AI 账号写好、等当前用户（主人）确认的草稿 */
    List<Article> listPending();

    /** 全部已发布文章的标题、时间和标签 */
    List<Article> listArchive();

    /** 标签相近的文章，最多 3 篇 */
    List<Article> listRelated(Integer id);

    /** 所有公开文章里的图片，新文章在前 */
    PageResult<GalleryImage> pageGallery(Integer page, Integer pageSize);

    Article getById(Integer id);

    Article add(ArticleRequest request);

    Article update(Integer id, ArticleRequest request);

    void delete(Integer id);

    List<TagCount> listPopularTags();
}
