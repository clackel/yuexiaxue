package moon.yukiss.controller;

import moon.yukiss.common.ApiResponse;
import moon.yukiss.common.ApiScope;
import moon.yukiss.common.BusinessException;
import moon.yukiss.service.RateLimiter;
import moon.yukiss.service.UploadLinkService;
import moon.yukiss.service.UploadStorage;
import moon.yukiss.utils.CurrentUser;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;

/** 图片上传（头像、文章插图和站点外观共用）。 */
@RestController
public class FileUploadController {
    private final UploadStorage storage;
    private final UploadLinkService uploadLinkService;
    private final RateLimiter rateLimiter;

    public FileUploadController(UploadStorage storage, UploadLinkService uploadLinkService, RateLimiter rateLimiter) {
        this.storage = storage;
        this.uploadLinkService = uploadLinkService;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping("/upload")
    public ApiResponse<Map<String, String>> upload(MultipartFile file) throws IOException {
        CurrentUser.requireScope(ApiScope.UPLOAD);
        return save(CurrentUser.requireId(), file);
    }

    /** 一次性上传地址，不需要登录：curl -F file=@图片.png 地址 */
    @PostMapping(value = "/upload/link/{token}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<Map<String, String>> uploadByLink(@PathVariable String token, MultipartFile file) throws IOException {
        return save(uploadLinkService.consume(token), file);
    }

    /** 同上，直接把图片作为请求体：curl -T 图片.png 地址 */
    @PutMapping("/upload/link/{token}")
    public ApiResponse<Map<String, String>> uploadRawByLink(@PathVariable String token, InputStream body) throws IOException {
        Integer userId = uploadLinkService.consume(token);
        return save(userId, body.readNBytes((int) UploadStorage.MAX_BYTES + 1));
    }

    private ApiResponse<Map<String, String>> save(Integer userId, MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("请选择要上传的图片");
        }
        return save(userId, file.getBytes());
    }

    private ApiResponse<Map<String, String>> save(Integer userId, byte[] data) throws IOException {
        rateLimiter.check(RateLimiter.Rule.UPLOAD, userId);
        return ApiResponse.ok(Map.of("url", storage.save(data)));
    }
}
