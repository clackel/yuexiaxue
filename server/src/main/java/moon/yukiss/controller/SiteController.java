package moon.yukiss.controller;

import moon.yukiss.common.ApiResponse;
import moon.yukiss.common.PageResult;
import moon.yukiss.dto.GalleryImage;
import moon.yukiss.dto.SiteSettings;
import moon.yukiss.service.ArticleService;
import moon.yukiss.service.SiteSettingService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 不需要登录的站点信息：外观设置和画廊。 */
@RestController
public class SiteController {
    private final SiteSettingService siteSettingService;
    private final ArticleService articleService;

    public SiteController(SiteSettingService siteSettingService, ArticleService articleService) {
        this.siteSettingService = siteSettingService;
        this.articleService = articleService;
    }

    @GetMapping("/site")
    public ApiResponse<SiteSettings> settings() {
        return ApiResponse.ok(siteSettingService.get());
    }

    @GetMapping("/gallery")
    public ApiResponse<PageResult<GalleryImage>> gallery(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "24") Integer pageSize
    ) {
        return ApiResponse.ok(articleService.pageGallery(page, pageSize));
    }
}
