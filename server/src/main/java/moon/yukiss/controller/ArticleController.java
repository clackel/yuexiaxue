package moon.yukiss.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import moon.yukiss.common.ApiResponse;
import moon.yukiss.common.PageResult;
import moon.yukiss.dto.ArticleRequest;
import moon.yukiss.dto.TagCount;
import moon.yukiss.entity.Article;
import moon.yukiss.service.ArticleService;
import moon.yukiss.service.ArticleViewService;
import moon.yukiss.utils.CurrentUser;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/articles")
public class ArticleController {
    private final ArticleService articleService;
    private final ArticleViewService articleViewService;

    public ArticleController(ArticleService articleService, ArticleViewService articleViewService) {
        this.articleService = articleService;
        this.articleViewService = articleViewService;
    }

    @GetMapping("/page")
    public ApiResponse<PageResult<Article>> page(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "published") String sort,
            @RequestParam(required = false) String tag,
            @RequestParam(defaultValue = "all") String scope
    ) {
        return ApiResponse.ok(articleService.page(page, pageSize, keyword, sort, tag, scope));
    }

    @GetMapping("/tags")
    public ApiResponse<List<TagCount>> popularTags() {
        return ApiResponse.ok(articleService.listPopularTags());
    }

    @GetMapping("/archive")
    public ApiResponse<List<Article>> archive() {
        return ApiResponse.ok(articleService.listArchive());
    }

    /** AI 账号写好、等我确认的草稿 */
    @GetMapping("/pending")
    public ApiResponse<List<Article>> pending() {
        return ApiResponse.ok(articleService.listPending());
    }

    @GetMapping("/mine")
    public ApiResponse<List<Article>> mine() {
        return ApiResponse.ok(articleService.listMine());
    }

    @GetMapping("/user/{authorId}")
    public ApiResponse<List<Article>> listByAuthor(@PathVariable Integer authorId) {
        return ApiResponse.ok(articleService.listByAuthor(authorId));
    }

    @GetMapping("/{id}")
    public ApiResponse<Article> getById(@PathVariable Integer id, HttpServletRequest request) {
        Article article = articleService.getById(id);
        // 作者和主人看自己的文章、AI 读文章都不计入浏览量；草稿没有浏览量
        boolean isReader = !article.isDraft()
                && !article.isManagedBy(CurrentUser.idOrNull())
                && CurrentUser.apiKeyIdOrNull() == null;
        if (isReader && articleViewService.record(id, request.getRemoteAddr(), request.getHeader(HttpHeaders.USER_AGENT))) {
            article.setViewCount(article.getViewCount() + 1);
        }
        return ApiResponse.ok(article);
    }

    @GetMapping("/{id}/related")
    public ApiResponse<List<Article>> related(@PathVariable Integer id) {
        return ApiResponse.ok(articleService.listRelated(id));
    }

    @PostMapping
    public ApiResponse<Article> add(@Valid @RequestBody ArticleRequest request) {
        return ApiResponse.ok(articleService.add(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<Article> update(
            @PathVariable Integer id,
            @Valid @RequestBody ArticleRequest request
    ) {
        return ApiResponse.ok(articleService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Integer id) {
        articleService.delete(id);
        return ApiResponse.ok("文章已删除");
    }
}
