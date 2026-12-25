package moon.yukiss.mapper;

import moon.yukiss.dto.AdminUser;
import moon.yukiss.dto.MentionedUser;
import moon.yukiss.entity.User;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface UserMapper {
    @Select("SELECT * FROM user WHERE username = #{username} AND is_deleted = 0")
    User findByUsername(String username);

    User findById(@Param("id") Integer id);

    /** 已注销的用户名也算占用，不能重新注册 */
    @Select("SELECT COUNT(*) > 0 FROM user WHERE username = #{username}")
    boolean existsByUsername(@Param("username") String username);

    @Select("SELECT COUNT(*) FROM user")
    long countAll();

    /** 按用户名批量查找未注销用户，用于解析评论中的 @ 提及 */
    @Select("""
            <script>
            SELECT id, username, nickname FROM user
            WHERE is_deleted = 0 AND username IN
            <foreach collection="usernames" item="name" open="(" separator="," close=")">#{name}</foreach>
            </script>
            """)
    List<MentionedUser> findMentionableByUsernames(@Param("usernames") List<String> usernames);

    @Insert("""
            INSERT INTO user (username, password, nickname, bio, account_type, owner_id, create_time, password_updated_time)
            VALUES (#{username}, #{password}, #{nickname}, #{bio}, #{accountType}, #{ownerId}, NOW(), NOW())
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    void insert(User user);

    @Update("UPDATE user SET avatar = #{avatarUrl} WHERE id = #{id} AND is_deleted = 0")
    void updateAvatar(@Param("avatarUrl") String avatarUrl, @Param("id") Integer id);

    @Update("UPDATE user SET nickname = #{nickname}, bio = #{bio}, gender = #{gender}, birthday = #{birthday}, location = #{location}, website = #{website} WHERE id = #{id} AND is_deleted = 0")
    void updateProfile(User user);

    @Update("UPDATE user SET password = #{password}, password_updated_time = NOW() WHERE id = #{id} AND is_deleted = 0")
    void updatePassword(@Param("id") Integer id, @Param("password") String password);

    @Update("UPDATE user SET last_login_time = NOW() WHERE id = #{id}")
    void updateLastLoginTime(Integer id);

    @Update("UPDATE user SET is_deleted = 1, deleted_time = NOW(), email = NULL WHERE id = #{id}")
    void deleteById(Integer id);

    // 在 MySQL 内比较时间，NOW() 与 FROM_UNIXTIME() 使用同一会话时区
    @Select("SELECT COUNT(*) > 0 FROM user WHERE id = #{id} AND is_deleted = 0 AND disabled_time IS NULL " +
            "AND (password_updated_time IS NULL OR password_updated_time <= FROM_UNIXTIME(#{issuedAt}))")
    boolean isTokenActive(@Param("id") Integer id, @Param("issuedAt") long issuedAt);

    // ---- 管理后台 ----

    @Select("""
            SELECT u.id, u.username, u.nickname, u.avatar, u.bio, u.account_type, u.owner_id, u.create_time,
                   u.last_login_time, u.disabled_time,
                   (SELECT COUNT(*) FROM article a WHERE a.author_id = u.id AND a.status = 'published') AS articleCount
            FROM user u
            WHERE u.is_deleted = 0
            ORDER BY u.id
            """)
    List<AdminUser> listForAdmin();

    @Update("UPDATE user SET disabled_time = CASE WHEN #{disabled} THEN NOW() ELSE NULL END WHERE id = #{id} AND is_deleted = 0")
    int setDisabled(@Param("id") Integer id, @Param("disabled") boolean disabled);

    @Update("UPDATE user SET account_type = #{accountType}, owner_id = #{ownerId} WHERE id = #{id} AND is_deleted = 0")
    int setAccountType(
            @Param("id") Integer id,
            @Param("accountType") String accountType,
            @Param("ownerId") Integer ownerId
    );
}
