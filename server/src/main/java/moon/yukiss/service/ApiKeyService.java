package moon.yukiss.service;

import moon.yukiss.common.ApiScope;
import moon.yukiss.common.BusinessException;
import moon.yukiss.entity.ApiKey;
import moon.yukiss.entity.User;
import moon.yukiss.mapper.ApiKeyMapper;
import moon.yukiss.mapper.UserMapper;
import moon.yukiss.utils.CurrentUser;
import moon.yukiss.utils.Tokens;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** AI 账号的接口密钥：只在创建时显示一次，数据库只存哈希，撤销后立即失效。 */
@Service
public class ApiKeyService {
    public static final String PREFIX = "yxx_";
    private static final int VISIBLE_LENGTH = 10;

    private final ApiKeyMapper apiKeyMapper;
    private final UserMapper userMapper;
    private final AuditService auditService;

    public ApiKeyService(ApiKeyMapper apiKeyMapper, UserMapper userMapper, AuditService auditService) {
        this.apiKeyMapper = apiKeyMapper;
        this.userMapper = userMapper;
        this.auditService = auditService;
    }

    /** 创建结果里带完整密钥，之后再也看不到 */
    public record CreatedKey(ApiKey apiKey, String secret) {
    }

    public CreatedKey create(Integer userId, String name, List<String> scopes) {
        User user = userMapper.findById(userId);
        if (user == null || !User.TYPE_AI.equals(user.getAccountType())) {
            throw new BusinessException("只能给 AI 账号创建密钥");
        }
        String secret = PREFIX + Tokens.random();
        ApiKey key = new ApiKey();
        key.setUserId(userId);
        key.setName(name.trim());
        key.setKeyPrefix(secret.substring(0, VISIBLE_LENGTH));
        key.setKeyHash(Tokens.hash(secret));
        key.setScopes(String.join(",", ApiScope.codes(scopes)));
        apiKeyMapper.insert(key, CurrentUser.requireId());
        auditService.record("key.create", "key", key.getId(), user.getNickname() + "：" + key.getName());
        return new CreatedKey(apiKeyMapper.findById(key.getId()), secret);
    }

    public List<ApiKey> list() {
        return apiKeyMapper.listActive();
    }

    public ApiKey update(Integer id, String name, List<String> scopes) {
        if (apiKeyMapper.update(id, name.trim(), String.join(",", ApiScope.codes(scopes))) == 0) {
            throw BusinessException.notFound("密钥不存在或已撤销");
        }
        ApiKey key = apiKeyMapper.findById(id);
        auditService.record("key.update", "key", id, key.getName() + "：" + key.getScopes());
        return key;
    }

    public void revoke(Integer id) {
        if (apiKeyMapper.revoke(id) == 0) {
            throw BusinessException.notFound("密钥不存在或已撤销");
        }
        auditService.record("key.revoke", "key", id, apiKeyMapper.findById(id).getName());
    }

    /** 验证密钥，返回与登录 token 相同结构的当前用户信息；无效时返回 null */
    public Map<String, Object> authenticate(String secret) {
        ApiKey key = apiKeyMapper.findActiveByHash(Tokens.hash(secret));
        if (key == null) {
            return null;
        }
        apiKeyMapper.touch(key.getId());
        Map<String, Object> claims = new HashMap<>();
        claims.put("id", key.getUserId());
        claims.put("username", key.getUsername());
        claims.put(CurrentUser.API_KEY_ID, key.getId());
        claims.put(CurrentUser.SCOPES, Set.copyOf(key.scopeList()));
        return claims;
    }
}
