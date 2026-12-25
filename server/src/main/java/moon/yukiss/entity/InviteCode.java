package moon.yukiss.entity;

import lombok.Data;

import java.util.Date;

/** 注册邀请码，只能用一次 */
@Data
public class InviteCode {
    private Integer id;
    private String code;
    private String note;
    private Date createTime;
    private Date expiresTime;
    private Integer usedBy;
    private String usedByNickname;
    private Date usedTime;
}
