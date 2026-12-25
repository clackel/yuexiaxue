package moon.yukiss.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.util.Date;

@Data
public class User {
    public static final String TYPE_HUMAN = "human";
    public static final String TYPE_AI = "ai";

    private Integer id;
    private String username;
    @JsonIgnore
    private String password;
    private String nickname;
    private String avatar;
    private String bio;
    private String gender;
    private Date birthday;
    private String location;
    private String website;
    private Date createTime;
    private Date lastLoginTime;
    private Date passwordUpdatedTime;
    private Integer followerCount;
    private Integer followingCount;
    /** 是否管理员，由服务器配置决定 */
    private Boolean admin;

    /** human 或 ai；不对外返回，读者看不出文章是谁写的 */
    @JsonIgnore
    private String accountType;
    @JsonIgnore
    private Integer ownerId;
    @JsonIgnore
    private Date disabledTime;
}
