package moon.yukiss.controller;

import jakarta.validation.Valid;
import moon.yukiss.common.ApiResponse;
import moon.yukiss.common.PageResult;
import moon.yukiss.dto.AdminUser;
import moon.yukiss.dto.AiAccountRequest;
import moon.yukiss.dto.ApiKeyRequest;
import moon.yukiss.dto.InviteRequest;
import moon.yukiss.dto.SiteSettings;
import moon.yukiss.entity.ApiKey;
import moon.yukiss.entity.AuditLog;
import moon.yukiss.entity.InviteCode;
import moon.yukiss.service.AccountAdminService;
import moon.yukiss.service.ApiKeyService;
import moon.yukiss.service.AuditService;
import moon.yukiss.service.SiteSettingService;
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
import java.util.Map;

/** 管理后台接口，由 AdminInterceptor 限制为管理员访问。 */
@RestController
@RequestMapping("/admin")
public class AdminController {
    private final AccountAdminService accountAdminService;
    private final ApiKeyService apiKeyService;
    private final SiteSettingService siteSettingService;
    private final AuditService auditService;

    public AdminController(
            AccountAdminService accountAdminService,
            ApiKeyService apiKeyService,
            SiteSettingService siteSettingService,
            AuditService auditService
    ) {
        this.accountAdminService = accountAdminService;
        this.apiKeyService = apiKeyService;
        this.siteSettingService = siteSettingService;
        this.auditService = auditService;
    }

    @GetMapping("/invites")
    public ApiResponse<List<InviteCode>> invites() {
        return ApiResponse.ok(accountAdminService.listInvites());
    }

    @PostMapping("/invites")
    public ApiResponse<Map<String, String>> createInvite(@Valid @RequestBody InviteRequest request) {
        return ApiResponse.ok(Map.of("code", accountAdminService.createInvite(request.getNote(), request.getDays())));
    }

    @DeleteMapping("/invites/{id}")
    public ApiResponse<Void> deleteInvite(@PathVariable Integer id) {
        accountAdminService.deleteInvite(id);
        return ApiResponse.ok("邀请码已作废");
    }

    @GetMapping("/users")
    public ApiResponse<List<AdminUser>> users() {
        return ApiResponse.ok(accountAdminService.listUsers());
    }

    @PostMapping("/users/{id}/disable")
    public ApiResponse<Void> disable(@PathVariable Integer id) {
        accountAdminService.setDisabled(id, true);
        return ApiResponse.ok("账号已停用，登录和密钥立即失效");
    }

    @PostMapping("/users/{id}/enable")
    public ApiResponse<Void> enable(@PathVariable Integer id) {
        accountAdminService.setDisabled(id, false);
        return ApiResponse.ok("账号已恢复");
    }

    /** 返回一次性令牌，由前端拼成链接（放在 # 后面，不会出现在服务器日志里） */
    @PostMapping("/users/{id}/reset-link")
    public ApiResponse<Map<String, Object>> resetLink(@PathVariable Integer id) {
        return ApiResponse.ok(Map.of(
                "token", accountAdminService.createPasswordReset(id),
                "hours", AccountAdminService.RESET_LINK_HOURS
        ));
    }

    @PostMapping("/users/{id}/ai")
    public ApiResponse<Void> markAi(@PathVariable Integer id) {
        accountAdminService.setAi(id, true);
        return ApiResponse.ok("已登记为 AI 账号");
    }

    @DeleteMapping("/users/{id}/ai")
    public ApiResponse<Void> unmarkAi(@PathVariable Integer id) {
        accountAdminService.setAi(id, false);
        return ApiResponse.ok("已改回普通账号");
    }

    @PostMapping("/ai-accounts")
    public ApiResponse<Map<String, Integer>> createAiAccount(@Valid @RequestBody AiAccountRequest request) {
        Integer id = accountAdminService.createAiAccount(request.getUsername(), request.getNickname(), request.getBio());
        return ApiResponse.ok(Map.of("id", id));
    }

    @GetMapping("/api-keys")
    public ApiResponse<List<ApiKey>> apiKeys() {
        return ApiResponse.ok(apiKeyService.list());
    }

    /** 完整密钥只在这里返回一次 */
    @PostMapping("/users/{id}/api-keys")
    public ApiResponse<ApiKeyService.CreatedKey> createApiKey(@PathVariable Integer id, @Valid @RequestBody ApiKeyRequest request) {
        return ApiResponse.ok(apiKeyService.create(id, request.getName(), request.getScopes()));
    }

    @PutMapping("/api-keys/{id}")
    public ApiResponse<ApiKey> updateApiKey(@PathVariable Integer id, @Valid @RequestBody ApiKeyRequest request) {
        return ApiResponse.ok(apiKeyService.update(id, request.getName(), request.getScopes()));
    }

    @DeleteMapping("/api-keys/{id}")
    public ApiResponse<Void> revokeApiKey(@PathVariable Integer id) {
        apiKeyService.revoke(id);
        return ApiResponse.ok("密钥已撤销");
    }

    @PutMapping("/site")
    public ApiResponse<SiteSettings> updateSite(@Valid @RequestBody SiteSettings settings) {
        return ApiResponse.ok(siteSettingService.save(settings));
    }

    @GetMapping("/audit")
    public ApiResponse<PageResult<AuditLog>> audit(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "30") Integer pageSize
    ) {
        return ApiResponse.ok(auditService.page(page, pageSize));
    }
}
