package moon.yukiss.mapper;

import moon.yukiss.dto.ArticleLink;
import moon.yukiss.dto.GalleryImage;
import moon.yukiss.dto.TagCount;
import moon.yukiss.entity.Article;
import moon.yukiss.entity.ArticleImage;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface ArticleMapper {
    List<Article> listByAuthor(
            @Param("authorId") Integer authorId,
            @Param("currentUserId") Integer currentUserId,
            @Param("includeDrafts") boolean includeDrafts
    );

    /** 不区分状态，可见性由 service 判断 */
    Article getById(
            @Param("id") Integer id,
            @Param("currentUserId") Integer currentUserId
    );

    /** followerId 不为空时只统计该用户关注的作者发布的文章 */
    long countPage(
            @Param("likeKeyword") String likeKeyword,
            @Param("fulltextKeyword") String fulltextKeyword,
            @Param("tag") String tag,
            @Param("followerId") Integer followerId
    );

    List<Article> page(
            @Param("currentUserId") Integer currentUserId,
            @Param("likeKeyword") String likeKeyword,
            @Param("fulltextKeyword") String fulltextKeyword,
            @Param("tag") String tag,
            @Param("followerId") Integer followerId,
            @Param("sort") String sort,
            @Param("offset") int offset,
            @Param("limit") int limit
    );

    // ---- 收藏 ----

    long countBookmarked(@Param("userId") Integer userId);

    List<Article> pageBookmarked(
            @Param("currentUserId") Integer currentUserId,
            @Param("offset") int offset,
            @Param("limit") int limit
    );

    /** AI 账号写好、等主人确认的草稿 */
    List<Article> listPending(@Param("currentUserId") Integer currentUserId);

    List<Article> listRelated(
            @Param("id") Integer id,
            @Param("currentUserId") Integer currentUserId,
            @Param("limit") int limit
    );

    /** 全部已发布文章的标题、时间和标签，用于归档 */
    List<Article> listArchive();

    @Select("""
            SELECT id, title FROM article
            WHERE status = 'published'
              AND (create_time < #{article.createTime} OR (create_time = #{article.createTime} AND id < #{article.id}))
            ORDER BY create_time DESC, id DESC LIMIT 1
            """)
    ArticleLink findPrevious(@Param("article") Article article);

    @Select("""
            SELECT id, title FROM article
            WHERE status = 'published'
              AND (create_time > #{article.createTime} OR (create_time = #{article.createTime} AND id > #{article.id}))
            ORDER BY create_time ASC, id ASC LIMIT 1
            """)
    ArticleLink findNext(@Param("article") Article article);

    /** 只取权限判断需要的字段 */
    @Select("""
            SELECT a.id, a.author_id, a.title, a.status, u.owner_id AS authorOwnerId
            FROM article a LEFT JOIN user u ON u.id = a.author_id
            WHERE a.id = #{id}
            """)
    Article findBasicById(@Param("id") Integer id);

    @Insert("""
            INSERT INTO article (author_id, title, content, status, excerpt, cover, auto_excerpt, read_minutes,
                                 create_time, update_time)
            VALUES (#{authorId}, #{title}, #{content}, #{status}, #{customExcerpt}, #{customCover}, #{autoExcerpt},
                    #{readMinutes}, NOW(), NOW())
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Article article);

    /** 草稿首次发布时把 create_time 更新为发布时间（必须写在 status 赋值之前） */
    @Update("""
            UPDATE article
            SET create_time = CASE WHEN status = 'draft' AND #{status} = 'published' THEN NOW() ELSE create_time END,
                title = #{title}, content = #{content}, status = #{status},
                excerpt = #{customExcerpt}, cover = #{customCover},
                auto_excerpt = #{autoExcerpt}, read_minutes = #{readMinutes}, update_time = NOW()
            WHERE id = #{id}
            """)
    int update(Article article);

    // ---- 冗余计数：每次从源表重新统计，避免并发下增减出错 ----

    @Update("""
            UPDATE article
            SET like_count = (SELECT COUNT(*) FROM article_like WHERE article_id = #{id})
            WHERE id = #{id}
            """)
    int refreshLikeCount(@Param("id") Integer id);

    @Update("""
            UPDATE article
            SET comment_count = (SELECT COUNT(*) FROM article_comment WHERE article_id = #{id}),
                last_comment_time = (SELECT MAX(create_time) FROM article_comment WHERE article_id = #{id})
            WHERE id = #{id}
            """)
    int refreshCommentStats(@Param("id") Integer id);

    @Select("SELECT like_count FROM article WHERE id = #{id}")
    int selectLikeCount(@Param("id") Integer id);

    @Update("""
            UPDATE article
            SET bookmark_count = (SELECT COUNT(*) FROM article_bookmark WHERE article_id = #{id})
            WHERE id = #{id}
            """)
    int refreshBookmarkCount(@Param("id") Integer id);

    @Select("SELECT bookmark_count FROM article WHERE id = #{id}")
    int selectBookmarkCount(@Param("id") Integer id);

    /** 浏览量由 ArticleViewService 在内存中累计后批量写入，这里按增量累加 */
    @Update("UPDATE article SET view_count = view_count + #{delta} WHERE id = #{id}")
    int addViewCount(@Param("id") Integer id, @Param("delta") long delta);

    // ---- 摘要与图片 ----

    @Select("SELECT id, content, cover AS customCover FROM article WHERE auto_excerpt IS NULL")
    List<Article> listWithoutSummary();

    @Update("UPDATE article SET auto_excerpt = #{autoExcerpt}, read_minutes = #{readMinutes} WHERE id = #{id}")
    int updateSummary(Article article);

    @Select("SELECT url, width, height, alt FROM article_image WHERE article_id = #{articleId} AND position > 0 ORDER BY position")
    List<ArticleImage> listImages(@Param("articleId") Integer articleId);

    int insertImages(@Param("articleId") Integer articleId, @Param("images") List<ArticleImage> images);

    @Delete("DELETE FROM article_image WHERE article_id = #{articleId}")
    int deleteImagesByArticleId(@Param("articleId") Integer articleId);

    @Select("""
            SELECT COUNT(*) FROM article_image i JOIN article a ON a.id = i.article_id
            WHERE i.position > 0 AND a.status = 'published'
            """)
    long countGallery();

    @Select("""
            SELECT i.url, i.width, i.height, i.alt, a.id AS articleId, a.title AS articleTitle, a.create_time
            FROM article_image i JOIN article a ON a.id = i.article_id
            WHERE i.position > 0 AND a.status = 'published'
            ORDER BY a.create_time DESC, a.id DESC, i.position
            LIMIT #{limit} OFFSET #{offset}
            """)
    List<GalleryImage> pageGallery(@Param("offset") int offset, @Param("limit") int limit);

    // ---- 标签 ----

    int insertTags(@Param("articleId") Integer articleId, @Param("tags") List<String> tags);

    @Delete("DELETE FROM article_tag WHERE article_id = #{articleId}")
    int deleteTagsByArticleId(@Param("articleId") Integer articleId);

    List<TagCount> listPopularTags(@Param("limit") int limit);

    // ---- 删除文章时的级联清理 ----

    @Delete("""
            DELETE FROM comment_like
            WHERE comment_id IN (
                SELECT id FROM article_comment WHERE article_id = #{articleId}
            )
            """)
    int deleteCommentLikesByArticleId(@Param("articleId") Integer articleId);

    @Update("UPDATE article_comment SET parent_id = NULL WHERE article_id = #{articleId}")
    int detachCommentRepliesByArticleId(@Param("articleId") Integer articleId);

    @Delete("DELETE FROM article_comment WHERE article_id = #{articleId}")
    int deleteCommentsByArticleId(@Param("articleId") Integer articleId);

    @Delete("DELETE FROM article_like WHERE article_id = #{articleId}")
    int deleteLikesByArticleId(@Param("articleId") Integer articleId);

    @Delete("DELETE FROM article_bookmark WHERE article_id = #{articleId}")
    int deleteBookmarksByArticleId(@Param("articleId") Integer articleId);

    @Delete("DELETE FROM notification WHERE article_id = #{articleId}")
    int deleteNotificationsByArticleId(@Param("articleId") Integer articleId);

    @Delete("DELETE FROM article WHERE id = #{id}")
    int deleteById(@Param("id") Integer id);
}
