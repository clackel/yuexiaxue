package moon.yukiss.entity;

import lombok.Data;

import java.util.Date;

/** 一条管理操作或 AI 写操作 */
@Data
public class AuditLog {
    private Integer id;
    private Integer actorId;
    private String actorNickname;
    /** AI 通过密钥操作时才有 */
    private Integer apiKeyId;
    private String apiKeyName;
    private String action;
    private String targetType;
    private Integer targetId;
    private String detail;
    private Date createTime;
}
