package moon.yukiss.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface PasswordResetMapper {
    @Insert("""
            INSERT INTO password_reset (user_id, token_hash, created_by, expires_time)
            VALUES (#{userId}, #{tokenHash}, #{createdBy}, DATE_ADD(NOW(), INTERVAL #{hours} HOUR))
            """)
    int insert(
            @Param("userId") Integer userId,
            @Param("tokenHash") String tokenHash,
            @Param("createdBy") Integer createdBy,
            @Param("hours") int hours
    );

    /** 没用过也没过期时返回对应用户，否则返回 null */
    @Select("SELECT user_id FROM password_reset WHERE token_hash = #{tokenHash} AND used_time IS NULL AND expires_time > NOW()")
    Integer findUserId(@Param("tokenHash") String tokenHash);

    /** 条件更新：同一个链接只能成功一次 */
    @Update("UPDATE password_reset SET used_time = NOW() WHERE token_hash = #{tokenHash} AND used_time IS NULL AND expires_time > NOW()")
    int markUsed(@Param("tokenHash") String tokenHash);

    /** 生成新链接或重置成功后，这个人其余的链接都作废 */
    @Delete("DELETE FROM password_reset WHERE user_id = #{userId} AND used_time IS NULL")
    int deleteUnused(@Param("userId") Integer userId);
}
