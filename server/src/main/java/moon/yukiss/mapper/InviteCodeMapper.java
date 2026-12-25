package moon.yukiss.mapper;

import moon.yukiss.entity.InviteCode;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface InviteCodeMapper {
    String USABLE = "used_by IS NULL AND (expires_time IS NULL OR expires_time > NOW())";

    @Insert("""
            INSERT INTO invite_code (code, note, created_by, expires_time)
            VALUES (#{code}, #{note}, #{createdBy}, DATE_ADD(NOW(), INTERVAL #{days} DAY))
            """)
    int insert(
            @Param("code") String code,
            @Param("note") String note,
            @Param("createdBy") Integer createdBy,
            @Param("days") int days
    );

    @Select("""
            SELECT i.*, u.nickname AS usedByNickname
            FROM invite_code i LEFT JOIN user u ON u.id = i.used_by
            ORDER BY i.used_by IS NOT NULL, i.id DESC
            LIMIT 200
            """)
    List<InviteCode> list();

    @Select("SELECT COUNT(*) > 0 FROM invite_code WHERE code = #{code} AND " + USABLE)
    boolean isUsable(@Param("code") String code);

    /** 条件更新：两个人同时用同一个邀请码时只有一个成功 */
    @Update("UPDATE invite_code SET used_by = #{userId}, used_time = NOW() WHERE code = #{code} AND " + USABLE)
    int claim(@Param("code") String code, @Param("userId") Integer userId);

    @Delete("DELETE FROM invite_code WHERE id = #{id} AND used_by IS NULL")
    int deleteUnused(@Param("id") Integer id);
}
