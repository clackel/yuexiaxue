package moon.yukiss.mapper;

import moon.yukiss.entity.ApiKey;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface ApiKeyMapper {
    @Insert("""
            INSERT INTO api_key (user_id, name, key_prefix, key_hash, scopes, created_by)
            VALUES (#{key.userId}, #{key.name}, #{key.keyPrefix}, #{key.keyHash}, #{key.scopes}, #{createdBy})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "key.id")
    int insert(@Param("key") ApiKey key, @Param("createdBy") Integer createdBy);

    @Select("SELECT * FROM api_key WHERE id = #{id}")
    ApiKey findById(@Param("id") Integer id);

    /** 只返回仍然有效的密钥：未撤销，且所属账号没有注销、停用 */
    @Select("""
            SELECT k.*, u.username
            FROM api_key k JOIN user u ON u.id = k.user_id
            WHERE k.key_hash = #{keyHash} AND k.revoked_time IS NULL
              AND u.is_deleted = 0 AND u.disabled_time IS NULL
            """)
    ApiKey findActiveByHash(@Param("keyHash") String keyHash);

    @Select("SELECT * FROM api_key WHERE revoked_time IS NULL ORDER BY id DESC")
    List<ApiKey> listActive();

    @Update("UPDATE api_key SET name = #{name}, scopes = #{scopes} WHERE id = #{id} AND revoked_time IS NULL")
    int update(@Param("id") Integer id, @Param("name") String name, @Param("scopes") String scopes);

    @Update("UPDATE api_key SET revoked_time = NOW() WHERE id = #{id} AND revoked_time IS NULL")
    int revoke(@Param("id") Integer id);

    /** 精确到分钟即可，避免每次调用都写库 */
    @Update("""
            UPDATE api_key SET last_used_time = NOW()
            WHERE id = #{id} AND (last_used_time IS NULL OR last_used_time < NOW() - INTERVAL 1 MINUTE)
            """)
    int touch(@Param("id") Integer id);
}
