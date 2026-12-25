package moon.yukiss.service.impl;

import moon.yukiss.common.ApiScope;
import moon.yukiss.common.BusinessException;
import moon.yukiss.common.PageResult;
import moon.yukiss.common.Paging;
import moon.yukiss.config.AdminPolicy;
import moon.yukiss.dto.ArticleRequest;
import moon.yukiss.dto.GalleryImage;
import moon.yukiss.dto.TagCount;
import moon.yukiss.entity.Article;
import moon.yukiss.entity.ArticleImage;
import moon.yukiss.entity.Notification;
import moon.yukiss.mapper.ArticleMapper;
import moon.yukiss.service.ArticleService;
import moon.yukiss.service.ArticleSummarizer;
import moon.yukiss.service.ArticleViewService;
import moon.yukiss.service.AuditService;
import moon.yukiss.service.NotificationService;
import moon.yukiss.service.RateLimiter;
import moon.yukiss.service.UploadStorage;
import moon.yukiss.utils.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class ArticleServiceImpl implements ArticleService {
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final int GALLERY_PAGE_SIZE = 24;
    private static final int RELATED_LIMIT = 3;
    private static final int MAX_KEYWORD_LENGTH = 80;
    static final int MAX_TAGS = 5;
    static final int MAX_TAG_LENGTH = 20;
    private static final int POPULAR_TAG_LIMIT = 100;
    private static final Set<String> ALLOWED_SORTS = Set.of("published", "commented", "likes", "comments", "views");
    private static final Set<String> ALLOWED_STATUSES = Set.of(Article.STATUS_PUBLISHED, Article.STATUS_DRAFT);
    static final String SCOPE_ALL = "all";
    static final String SCOPE_FOLLOWING = "following";

    private final ArticleMapper articleMapper;
    private final ArticleViewService articleViewService;
    private final ArticleSummarizer articleSummarizer;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final AdminPolicy adminPolicy;
    private final RateLimiter rateLimiter;

    public ArticleServiceImpl(
            ArticleMapper articleMapper,
            ArticleViewService articleViewService,
            ArticleSummarizer articleSummarizer,
            NotificationService notificationService,
            AuditService auditService,
            AdminPolicy adminPolicy,
            RateLimiter rateLimiter
    ) {
        this.articleMapper = articleMapper;
        this.articleViewService = articleViewService;
        this.articleSummarizer = articleSummarizer;
        this.notificationService = notificationService;
        this.auditService = auditService;
        this.adminPolicy = adminPolicy;
        this.rateLimiter = rateLimiter;
    }

    @Override
    public PageResult<Article> page(Integer page, Integer pageSize, String keyword, String sort, String tag, String scope) {
        Paging paging = Paging.of(page, pageSize, DEFAULT_PAGE_SIZE);
        String normalizedKeyword = normalizeKeyword(keyword);
        String likeKeyword = normalizedKeyword == null ? null : escapeLike(normalizedKeyword);
        String fulltextKeyword = normalizedKeyword == null ? null : toFulltextPhrase(normalizedKeyword);
        String normalizedTag = tag == null || tag.isBlank() ? null : normalizeTag(tag);
        String normalizedSort = normalizeSort(sort);
        // 关注动态只对登录用户有意义，未登录时返回 401 而不是空列表
        Integer followerId = SCOPE_FOLLOWING.equals(normalizeScope(scope)) ? CurrentUser.requireId() : null;

        long total = articleMapper.countPage(likeKeyword, fulltextKeyword, normalizedTag, followerId);
        List<Article> items = total == 0
                ? List.of()
                : articleMapper.page(
                        CurrentUser.idOrNull(),
                        likeKeyword,
                        fulltextKeyword,
                        normalizedTag,
                        followerId,
                        normalizedSort,
                        paging.offset(),
                        paging.size()
                );
        return paging.result(items, total);
    }

    @Override
    public List<Article> listMine() {
        Integer userId = CurrentUser.requireId();
        return articleMapper.listByAuthor(userId, userId, true);
    }

    @Override
    public List<Article> listByAuthor(Integer authorId) {
        if (authorId == null || authorId < 1) {
            throw BusinessException.notFound("用户不存在");
        }
        return articleMapper.listByAuthor(authorId, CurrentUser.idOrNull(), false);
    }

    @Override
    public List<Article> listPending() {
        return articleMapper.listPending(CurrentUser.requireId());
    }

    @Override
    public List<Article> listArchive() {
        return articleMapper.listArchive();
    }

    @Override
    public List<Article> listRelated(Integer id) {
        requireVisibleArticle(id);
        return articleMapper.listRelated(id, CurrentUser.idOrNull(), RELATED_LIMIT);
    }

    @Override
    public PageResult<GalleryImage> pageGallery(Integer page, Integer pageSize) {
        Paging paging = Paging.of(page, pageSize, GALLERY_PAGE_SIZE);
        long total = articleMapper.countGallery();
        return paging.result(total == 0 ? List.of() : articleMapper.pageGallery(paging.offset(), paging.size()), total);
    }

    @Override
    public Article getById(Integer id) {
        Article article = requireVisibleArticle(id);
        article.setImages(articleMapper.listImages(id));
        if (!article.isDraft()) {
            article.setPrevious(articleMapper.findPrevious(article));
            article.setNext(articleMapper.findNext(article));
        }
        boolean managed = article.isManagedBy(CurrentUser.idOrNull());
        article.setCanEdit(managed);
        article.setCanDelete(managed || adminPolicy.isCurrentAdmin());
        int storedViews = article.getViewCount() == null ? 0 : article.getViewCount();
        article.setViewCount((int) Math.min(Integer.MAX_VALUE, storedViews + articleViewService.pendingCount(id)));
        return article;
    }

    @Override
    @Transactional
    public Article add(ArticleRequest request) {
        Integer userId = CurrentUser.requireId();
        CurrentUser.requireScope(ApiScope.DRAFT);
        rateLimiter.check(RateLimiter.Rule.ARTICLE_CREATE, userId);
        Article article = new Article();
        article.setAuthorId(userId);
        List<String> tags = applyRequest(article, request);
        requirePublishScope(!article.isDraft());
        List<ArticleImage> images = articleSummarizer.summarize(article);
        articleMapper.insert(article);
        replaceTags(article.getId(), tags);
        replaceImages(article.getId(), images);

        Article saved = getById(article.getId());
        auditService.recordAi(saved.isDraft() ? "article.draft" : "article.publish", "article", saved.getId(), saved.getTitle());
        if (saved.isDraft() && saved.getAuthorOwnerId() != null) {
            notificationService.notify(saved.getAuthorOwnerId(), userId, Notification.TYPE_AI_DRAFT, saved.getId(), null);
        }
        return saved;
    }

    @Override
    @Transactional
    public Article update(Integer id, ArticleRequest request) {
        Integer userId = CurrentUser.requireId();
        CurrentUser.requireScope(ApiScope.DRAFT);
        rateLimiter.check(RateLimiter.Rule.ARTICLE_UPDATE, userId);
        Article article = requireVisibleArticle(id);
        if (!article.isManagedBy(userId)) {
            throw BusinessException.forbidden("只能修改或删除自己的文章");
        }
        if (request.getBaseUpdateTime() != null && request.getBaseUpdateTime().getTime() != article.getUpdateTime().getTime()) {
            throw BusinessException.conflict("这篇文章在别处被改过");
        }
        boolean wasPublished = !article.isDraft();
        List<String> tags = applyRequest(article, request);
        // 已发布的文章改了就直接对读者可见，撤回成草稿同样会影响读者
        requirePublishScope(wasPublished || !article.isDraft());
        List<ArticleImage> images = articleSummarizer.summarize(article);
        articleMapper.update(article);
        replaceTags(id, tags);
        replaceImages(id, images);
        auditService.recordAi(!wasPublished && !article.isDraft() ? "article.publish" : "article.update",
                "article", id, article.getTitle());
        return getById(id);
    }

    @Override
    @Transactional
    public void delete(Integer id) {
        Integer userId = CurrentUser.requireId();
        CurrentUser.requireScope(ApiScope.DELETE);
        Article article = requireVisibleArticle(id);
        boolean managed = article.isManagedBy(userId);
        if (!managed && !adminPolicy.isCurrentAdmin()) {
            throw BusinessException.forbidden("只能修改或删除自己的文章");
        }
        articleMapper.deleteCommentLikesByArticleId(id);
        articleMapper.detachCommentRepliesByArticleId(id);
        articleMapper.deleteCommentsByArticleId(id);
        articleMapper.deleteLikesByArticleId(id);
        articleMapper.deleteBookmarksByArticleId(id);
        articleMapper.deleteTagsByArticleId(id);
        articleMapper.deleteImagesByArticleId(id);
        articleMapper.deleteNotificationsByArticleId(id);
        articleMapper.deleteById(id);
        if (managed) {
            auditService.recordAi("article.delete", "article", id, article.getTitle());
        } else {
            auditService.record("article.remove", "article", id, article.getTitle());
        }
    }

    @Override
    public List<TagCount> listPopularTags() {
        return articleMapper.listPopularTags(POPULAR_TAG_LIMIT);
    }

    /** 不存在，或是别人的草稿时都返回 404 */
    private Article requireVisibleArticle(Integer id) {
        Integer userId = CurrentUser.idOrNull();
        Article article = id == null || id < 1 ? null : articleMapper.getById(id, userId);
        if (article == null || !article.isVisibleTo(userId)) {
            throw BusinessException.notFound("文章不存在");
        }
        return article;
    }

    private void requirePublishScope(boolean touchesPublished) {
        if (touchesPublished && !CurrentUser.hasScope(ApiScope.PUBLISH)) {
            throw BusinessException.forbidden("这把密钥只能写草稿：请把 status 设为 draft，由主人确认后发布");
        }
    }

    /** 写入标题、正文、状态、摘要和封面，返回规范化后的标签 */
    private List<String> applyRequest(Article article, ArticleRequest request) {
        String status = normalizeStatus(request.getStatus());
        String content = request.getContent() == null ? "" : request.getContent().trim();
        if (Article.STATUS_PUBLISHED.equals(status) && content.isEmpty()) {
            throw new BusinessException("请填写文章正文");
        }
        article.setTitle(request.getTitle().trim());
        article.setContent(content);
        article.setStatus(status);
        if (request.getExcerpt() != null) {
            article.setCustomExcerpt(request.getExcerpt().isBlank() ? null : request.getExcerpt().trim());
        }
        if (request.getCover() != null) {
            article.setCustomCover(normalizeCover(request.getCover().trim()));
        }
        return normalizeTags(request.getTags());
    }

    private static String normalizeCover(String cover) {
        if (cover.isEmpty()) {
            return null;
        }
        if (!cover.startsWith(UploadStorage.URL_PREFIX) && !cover.matches("(?i)https?://\\S+")) {
            throw new BusinessException("封面需要是已上传的图片或 http(s) 图片地址");
        }
        return cover;
    }

    private void replaceImages(Integer articleId, List<ArticleImage> images) {
        articleMapper.deleteImagesByArticleId(articleId);
        if (!images.isEmpty()) {
            articleMapper.insertImages(articleId, images);
        }
    }

    private void replaceTags(Integer articleId, List<String> tags) {
        articleMapper.deleteTagsByArticleId(articleId);
        if (!tags.isEmpty()) {
            articleMapper.insertTags(articleId, tags);
        }
    }

    private String normalizeStatus(String status) {
        if (status == null || status.isBlank()) {
            return Article.STATUS_PUBLISHED;
        }
        String normalized = status.trim().toLowerCase(Locale.ROOT);
        if (!ALLOWED_STATUSES.contains(normalized)) {
            throw new BusinessException("文章状态仅支持 published 或 draft");
        }
        return normalized;
    }

    /** 去掉首尾空白和开头的 #，忽略空标签，按不区分大小写去重并保留首次出现的写法 */
    static List<String> normalizeTags(List<String> tags) {
        if (tags == null) {
            return List.of();
        }
        Map<String, String> unique = new LinkedHashMap<>();
        for (String tag : tags) {
            if (tag == null || tag.isBlank()) {
                continue;
            }
            String normalized = normalizeTag(tag);
            unique.putIfAbsent(normalized.toLowerCase(Locale.ROOT), normalized);
        }
        if (unique.size() > MAX_TAGS) {
            throw new BusinessException("每篇文章最多 " + MAX_TAGS + " 个标签");
        }
        return new ArrayList<>(unique.values());
    }

    private static String normalizeTag(String tag) {
        String normalized = tag.trim();
        while (normalized.startsWith("#")) {
            normalized = normalized.substring(1).trim();
        }
        if (normalized.isEmpty()) {
            throw new BusinessException("标签不能为空");
        }
        if (normalized.length() > MAX_TAG_LENGTH) {
            throw new BusinessException("标签不能超过 " + MAX_TAG_LENGTH + " 个字符");
        }
        if (normalized.contains(",")) {
            throw new BusinessException("标签不能包含逗号");
        }
        return normalized;
    }

    private String normalizeKeyword(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        String normalized = keyword.trim();
        if (normalized.length() > MAX_KEYWORD_LENGTH) {
            throw new BusinessException("搜索关键词不能超过 80 个字符");
        }
        return normalized;
    }

    /** 转义 LIKE 通配符，使 % 和 _ 按字面匹配（MySQL 默认转义符为反斜杠） */
    static String escapeLike(String keyword) {
        return keyword.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /**
     * 生成全文检索条件，只用于缩小候选范围，最终仍由 LIKE 精确匹配（见 ArticleMapper.xml）。
     * 关键词按非字母数字字符拆成片段，要求每个片段都出现（+"片段"），得到的候选集一定包含所有真正匹配的文章。
     * ngram 的最小单位是 2 个字符，任一片段不足 2 个字符时无法用索引，返回 null 直接用 LIKE。
     */
    static String toFulltextPhrase(String keyword) {
        List<String> terms = new ArrayList<>();
        for (String fragment : keyword.split("[^\\p{L}\\p{N}]+")) {
            if (fragment.isEmpty()) {
                continue;
            }
            if (fragment.codePointCount(0, fragment.length()) < 2) {
                return null;
            }
            terms.add("+\"" + fragment + "\"");
        }
        return terms.isEmpty() ? null : String.join(" ", terms);
    }

    private String normalizeSort(String sort) {
        String normalized = sort == null || sort.isBlank() ? "published" : sort.trim().toLowerCase(Locale.ROOT);
        if ("latest".equals(normalized)) {
            normalized = "published";
        } else if ("popular".equals(normalized)) {
            normalized = "likes";
        }
        if (!ALLOWED_SORTS.contains(normalized)) {
            throw new BusinessException("排序方式仅支持 published、commented、likes、comments 或 views");
        }
        return normalized;
    }

    private String normalizeScope(String scope) {
        String normalized = scope == null || scope.isBlank() ? SCOPE_ALL : scope.trim().toLowerCase(Locale.ROOT);
        if (!SCOPE_ALL.equals(normalized) && !SCOPE_FOLLOWING.equals(normalized)) {
            throw new BusinessException("范围仅支持 all 或 following");
        }
        return normalized;
    }
}
