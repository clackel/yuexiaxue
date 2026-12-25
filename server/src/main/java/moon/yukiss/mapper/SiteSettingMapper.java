package moon.yukiss.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

@Mapper
public interface SiteSettingMapper {
    @Select("SELECT name, value FROM site_setting")
    List<Map<String, String>> list();

    @Insert("""
            INSERT INTO site_setting (name, value, update_time) VALUES (#{name}, #{value}, NOW())
            ON DUPLICATE KEY UPDATE value = #{value}, update_time = NOW()
            """)
    int save(@Param("name") String name, @Param("value") String value);
}
