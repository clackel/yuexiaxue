package moon.yukiss.service.impl;

import moon.yukiss.common.ApiScope;
import moon.yukiss.common.BusinessException;
import moon.yukiss.config.AdminPolicy;
import moon.yukiss.dto.RegisterRequest;
import moon.yukiss.dto.UpdateProfileRequest;
import moon.yukiss.entity.User;
import moon.yukiss.mapper.InviteCodeMapper;
import moon.yukiss.mapper.NotificationMapper;
import moon.yukiss.mapper.PasswordResetMapper;
import moon.yukiss.mapper.UserFollowMapper;
import moon.yukiss.mapper.UserMapper;
import moon.yukiss.service.AuditService;
import moon.yukiss.service.UploadStorage;
import moon.yukiss.service.UserService;
import moon.yukiss.utils.CurrentUser;
import moon.yukiss.utils.PasswordHasher;
import moon.yukiss.utils.Tokens;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class UserServiceImpl implements UserService {
    private final UserMapper userMapper;
    private final UserFollowMapper userFollowMapper;
    private final NotificationMapper notificationMapper;
    private final InviteCodeMapper inviteCodeMapper;
    private final PasswordResetMapper passwordResetMapper;
    private final PasswordHasher passwordHasher;
    private final AdminPolicy adminPolicy;
    private final AuditService auditService;

    public UserServiceImpl(
            UserMapper userMapper,
            UserFollowMapper userFollowMapper,
            NotificationMapper notificationMapper,
            InviteCodeMapper inviteCodeMapper,
            PasswordResetMapper passwordResetMapper,
            PasswordHasher passwordHasher,
            AdminPolicy adminPolicy,
            AuditService auditService
    ) {
        this.userMapper = userMapper;
        this.userFollowMapper = userFollowMapper;
        this.notificationMapper = notificationMapper;
        this.inviteCodeMapper = inviteCodeMapper;
        this.passwordResetMapper = passwordResetMapper;
        this.passwordHasher = passwordHasher;
        this.adminPolicy = adminPolicy;
        this.auditService = auditService;
    }

    @Override
    public User login(String username, String password) {
        User user = userMapper.findByUsername(normalizeUsername(username));
        if (user == null || !passwordHasher.matches(password, user.getPassword())) {
            throw new BusinessException("用户名或密码不正确");
        }
        if (user.getDisabledTime() != null) {
            throw BusinessException.forbidden("账号已停用，请联系站长");
        }
        userMapper.updateLastLoginTime(user.getId());
        return getById(user.getId());
    }

    @Override
    @Transactional
    public User register(RegisterRequest request) {
        String username = normalizeUsername(request.getUsername());
        String inviteCode = request.getInviteCode() == null ? "" : request.getInviteCode().trim().toUpperCase(Locale.ROOT);
        boolean firstAdmin = inviteCode.isEmpty() && adminPolicy.isAdmin(username) && userMapper.countAll() == 0;
        // 先验邀请码再查重名，没有邀请码的人无法用注册接口探测用户名
        if (!firstAdmin && (inviteCode.isEmpty() || !inviteCodeMapper.isUsable(inviteCode))) {
            throw new BusinessException("邀请码无效或已被使用");
        }
        if (userMapper.existsByUsername(username)) {
            throw new BusinessException("用户名已存在");
        }

        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordHasher.hash(request.getPassword()));
        user.setNickname(normalizeText(request.getNickname(), 30, username));
        user.setAccountType(User.TYPE_HUMAN);
        userMapper.insert(user);
        if (!firstAdmin && inviteCodeMapper.claim(inviteCode, user.getId()) == 0) {
            throw new BusinessException("邀请码无效或已被使用");
        }
        return getById(user.getId());
    }

    @Override
    public User getById(Integer id) {
        User user = userMapper.findById(id);
        if (user == null) {
            throw new BusinessException("用户不存在或已注销");
        }
        user.setPassword(null);
        user.setAdmin(adminPolicy.isAdmin(user.getUsername()));
        return user;
    }

    @Override
    public User updateProfile(Integer id, UpdateProfileRequest request) {
        CurrentUser.requireScope(ApiScope.PROFILE);
        User user = getById(id);
        user.setNickname(normalizeText(request.getNickname(), 30, user.getUsername()));
        user.setBio(normalizeText(request.getBio(), 300, null));
        user.setGender(normalizeText(request.getGender(), 20, null));
        user.setBirthday(request.getBirthday());
        user.setLocation(normalizeText(request.getLocation(), 80, null));
        user.setWebsite(normalizeWebsite(request.getWebsite()));
        userMapper.updateProfile(user);
        auditService.recordAi("profile.update", "user", id, null);
        return getById(id);
    }

    @Override
    public void changePassword(Integer id, String oldPassword, String newPassword) {
        User user = userMapper.findById(id);
        if (user == null || !passwordHasher.matches(oldPassword, user.getPassword())) {
            throw new BusinessException("当前密码不正确");
        }
        userMapper.updatePassword(id, passwordHasher.hash(newPassword));
    }

    @Override
    @Transactional
    public void resetPassword(String token, String newPassword) {
        String tokenHash = Tokens.hash(token.trim());
        Integer userId = passwordResetMapper.findUserId(tokenHash);
        // 先校验并计算新密码，密码不合格时链接还能继续用
        String password = passwordHasher.hash(newPassword);
        if (userId == null || passwordResetMapper.markUsed(tokenHash) == 0) {
            throw new BusinessException("重置链接已失效，请联系站长重新生成");
        }
        userMapper.updatePassword(userId, password);
        passwordResetMapper.deleteUnused(userId);
    }

    @Override
    public User updateAvatar(String avatarUrl, Integer id) {
        CurrentUser.requireScope(ApiScope.PROFILE);
        getById(id);
        String avatar = avatarUrl == null || avatarUrl.isBlank() ? null : avatarUrl.trim();
        if (avatar != null && (avatar.length() > 255
                || !(avatar.startsWith(UploadStorage.URL_PREFIX) || avatar.matches("(?i)https?://\\S+")))) {
            throw new BusinessException("头像需要是已上传的图片或 http(s) 图片地址");
        }
        userMapper.updateAvatar(avatar, id);
        return getById(id);
    }

    @Override
    @Transactional
    public void deleteAccount(Integer id, String password) {
        User user = userMapper.findById(id);
        if (user == null || !passwordHasher.matches(password, user.getPassword())) {
            throw new BusinessException("密码确认失败，无法注销账号");
        }
        userFollowMapper.deleteAllByUserId(id);
        notificationMapper.deleteByRecipient(id);
        passwordResetMapper.deleteUnused(id);
        userMapper.deleteById(id);
    }

    private String normalizeUsername(String username) {
        if (username == null || !username.matches("^[A-Za-z0-9_]{3,20}$")) {
            throw new BusinessException("用户名需要 3-20 位，只能包含字母、数字和下划线");
        }
        return username.trim();
    }

    /** 主页链接会直接显示给读者，只允许 http(s) */
    private String normalizeWebsite(String value) {
        String website = normalizeText(value, 170, null);
        if (website == null || website.matches("(?i)https?://\\S+")) {
            return website;
        }
        if (website.matches("(?i)[a-z][a-z0-9+.-]*:.*") || website.matches(".*\\s.*")) {
            throw new BusinessException("个人网站需要是 http(s) 地址");
        }
        return "https://" + website;
    }

    private String normalizeText(String value, int maxLength, String fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new BusinessException("输入内容不能超过 " + maxLength + " 个字符");
        }
        return trimmed;
    }
}
