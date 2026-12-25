package moon.yukiss.service;

import moon.yukiss.common.BusinessException;
import moon.yukiss.config.AdminPolicy;
import moon.yukiss.dto.AdminUser;
import moon.yukiss.entity.InviteCode;
import moon.yukiss.entity.User;
import moon.yukiss.mapper.InviteCodeMapper;
import moon.yukiss.mapper.PasswordResetMapper;
import moon.yukiss.mapper.UserMapper;
import moon.yukiss.utils.CurrentUser;
import moon.yukiss.utils.PasswordHasher;
import moon.yukiss.utils.Tokens;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 管理后台对账号和邀请码的操作。调用前由 AdminInterceptor 确认是管理员。 */
@Service
public class AccountAdminService {
    public static final int RESET_LINK_HOURS = 24;
    private static final int INVITE_CODE_LENGTH = 10;

    private final UserMapper userMapper;
    private final InviteCodeMapper inviteCodeMapper;
    private final PasswordResetMapper passwordResetMapper;
    private final PasswordHasher passwordHasher;
    private final AdminPolicy adminPolicy;
    private final AuditService auditService;

    public AccountAdminService(
            UserMapper userMapper,
            InviteCodeMapper inviteCodeMapper,
            PasswordResetMapper passwordResetMapper,
            PasswordHasher passwordHasher,
            AdminPolicy adminPolicy,
            AuditService auditService
    ) {
        this.userMapper = userMapper;
        this.inviteCodeMapper = inviteCodeMapper;
        this.passwordResetMapper = passwordResetMapper;
        this.passwordHasher = passwordHasher;
        this.adminPolicy = adminPolicy;
        this.auditService = auditService;
    }

    // ---- 邀请码 ----

    public List<InviteCode> listInvites() {
        return inviteCodeMapper.list();
    }

    public String createInvite(String note, int days) {
        String code = Tokens.readable(INVITE_CODE_LENGTH);
        String trimmedNote = note == null || note.isBlank() ? null : note.trim();
        inviteCodeMapper.insert(code, trimmedNote, CurrentUser.requireId(), days);
        auditService.record("invite.create", "invite", null, trimmedNote);
        return code;
    }

    public void deleteInvite(Integer id) {
        if (inviteCodeMapper.deleteUnused(id) == 0) {
            throw BusinessException.notFound("邀请码不存在或已被使用");
        }
        auditService.record("invite.delete", "invite", id, null);
    }

    // ---- 账号 ----

    public List<AdminUser> listUsers() {
        List<AdminUser> users = userMapper.listForAdmin();
        users.forEach(user -> user.setAdmin(adminPolicy.isAdmin(user.getUsername())));
        return users;
    }

    public void setDisabled(Integer userId, boolean disabled) {
        User user = requireOtherUser(userId);
        userMapper.setDisabled(userId, disabled);
        auditService.record(disabled ? "user.disable" : "user.enable", "user", userId, user.getNickname());
    }

    /** 返回一次性令牌；这个人之前没用过的链接同时作废 */
    @Transactional
    public String createPasswordReset(Integer userId) {
        User user = requireUser(userId);
        passwordResetMapper.deleteUnused(userId);
        String token = Tokens.random();
        passwordResetMapper.insert(userId, Tokens.hash(token), CurrentUser.requireId(), RESET_LINK_HOURS);
        auditService.record("user.reset_link", "user", userId, user.getNickname());
        return token;
    }

    /** 登记为 AI 账号后，它写的草稿会出现在主人的“待确认”里 */
    public void setAi(Integer userId, boolean ai) {
        User user = requireOtherUser(userId);
        userMapper.setAccountType(userId, ai ? User.TYPE_AI : User.TYPE_HUMAN, ai ? CurrentUser.requireId() : null);
        auditService.record(ai ? "user.mark_ai" : "user.mark_human", "user", userId, user.getNickname());
    }

    /** 新建的 AI 账号没有可用的登录密码，只能用密钥访问 */
    public Integer createAiAccount(String username, String nickname, String bio) {
        if (userMapper.existsByUsername(username)) {
            throw new BusinessException("用户名已存在");
        }
        User user = new User();
        user.setUsername(username);
        user.setNickname(nickname.trim());
        user.setBio(bio == null || bio.isBlank() ? null : bio.trim());
        user.setPassword(passwordHasher.hash("a1" + Tokens.random()));
        user.setAccountType(User.TYPE_AI);
        user.setOwnerId(CurrentUser.requireId());
        userMapper.insert(user);
        auditService.record("user.create_ai", "user", user.getId(), user.getNickname());
        return user.getId();
    }

    private User requireUser(Integer userId) {
        User user = userId == null ? null : userMapper.findById(userId);
        if (user == null) {
            throw BusinessException.notFound("用户不存在或已注销");
        }
        return user;
    }

    /** 不能停用管理员，也不能把管理员登记成 AI，避免把自己关在门外 */
    private User requireOtherUser(Integer userId) {
        User user = requireUser(userId);
        if (adminPolicy.isAdmin(user.getUsername())) {
            throw new BusinessException("不能对管理员账号做这个操作");
        }
        return user;
    }
}
