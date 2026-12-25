package moon.yukiss.mapper;

import moon.yukiss.entity.AuditLog;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface AuditLogMapper {
    @Insert("""
            INSERT INTO audit_log (actor_id, api_key_id, action, target_type, target_id, detail)
            VALUES (#{actorId}, #{apiKeyId}, #{action}, #{targetType}, #{targetId}, #{detail})
            """)
    int insert(AuditLog entry);

    @Select("SELECT COUNT(*) FROM audit_log")
    long count();

    @Select("""
            SELECT l.*, u.nickname AS actorNickname, k.name AS apiKeyName
            FROM audit_log l
            LEFT JOIN user u ON u.id = l.actor_id
            LEFT JOIN api_key k ON k.id = l.api_key_id
            ORDER BY l.id DESC
            LIMIT #{limit} OFFSET #{offset}
            """)
    List<AuditLog> page(@Param("offset") int offset, @Param("limit") int limit);
}
