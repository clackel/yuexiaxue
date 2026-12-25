package moon.yukiss.service;

import moon.yukiss.dto.RegisterRequest;
import moon.yukiss.dto.UpdateProfileRequest;
import moon.yukiss.entity.User;

public interface UserService {
    User login(String username, String password);

    /** 需要邀请码；只有全新安装时，配置里的管理员可以不用邀请码注册第一个账号 */
    User register(RegisterRequest request);

    User getById(Integer id);

    User updateProfile(Integer id, UpdateProfileRequest request);

    void changePassword(Integer id, String oldPassword, String newPassword);

    /** 用管理员生成的一次性链接设置新密码，之前的登录状态全部失效 */
    void resetPassword(String token, String newPassword);

    User updateAvatar(String avatarUrl, Integer id);

    void deleteAccount(Integer id, String password);
}
