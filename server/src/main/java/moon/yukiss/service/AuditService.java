package moon.yukiss.service;

import moon.yukiss.common.PageResult;
import moon.yukiss.common.Paging;
import moon.yukiss.entity.AuditLog;
import moon.yukiss.mapper.AuditLogMapper;
import moon.yukiss.utils.ArticleText;
import moon.yukiss.utils.CurrentUser;
import org.springframework.stereotype.Service;

import java.util.List;

/** 操作记录：管理员的操作，以及 AI 通过密钥做的写操作。 */
@Service
public class AuditService {
    private static final int MAX_DETAIL_LENGTH = 200;

    private final AuditLogMapper auditLogMapper;

    public AuditService(AuditLogMapper auditLogMapper) {
        this.auditLogMapper = auditLogMapper;
    }

    public void record(String action, String targetType, Integer targetId, String detail) {
        AuditLog entry = new AuditLog();
        entry.setActorId(CurrentUser.idOrNull());
        entry.setApiKeyId(CurrentUser.apiKeyIdOrNull());
        entry.setAction(action);
        entry.setTargetType(targetType);
        entry.setTargetId(targetId);
        entry.setDetail(detail == null ? null : ArticleText.truncate(detail, MAX_DETAIL_LENGTH));
        auditLogMapper.insert(entry);
    }

    /** 只在当前请求来自 AI 密钥时记录 */
    public void recordAi(String action, String targetType, Integer targetId, String detail) {
        if (CurrentUser.apiKeyIdOrNull() != null) {
            record(action, targetType, targetId, detail);
        }
    }

    public PageResult<AuditLog> page(Integer page, Integer pageSize) {
        Paging paging = Paging.of(page, pageSize, 30);
        long total = auditLogMapper.count();
        List<AuditLog> items = total == 0 ? List.of() : auditLogMapper.page(paging.offset(), paging.size());
        return paging.result(items, total);
    }
}
