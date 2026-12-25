package moon.yukiss.dto;

import lombok.Data;

import java.util.Date;

/** 管理后台的账号列表。不含邮箱等个人信息。 */
@Data
public class AdminUser {
    private Integer id;
    private String username;
    private String nickname;
    private String avatar;
    private String bio;
    /** human 或 ai */
    private String accountType;
    private Integer ownerId;
    private Date createTime;
    private Date lastLoginTime;
    private Date disabledTime;
    private Integer articleCount;
    private Boolean admin;
}
