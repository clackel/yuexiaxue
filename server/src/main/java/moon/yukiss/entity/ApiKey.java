package moon.yukiss.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.Arrays;
import java.util.Date;
import java.util.List;

/** AI 账号的接口密钥。完整密钥只在创建时返回一次。 */
@Data
public class ApiKey {
    private Integer id;
    private Integer userId;
    private String name;
    private String keyPrefix;
    @JsonIgnore
    private String keyHash;
    /** 逗号分隔 */
    @JsonIgnore
    private String scopes;
    @JsonIgnore
    private String username;
    private Date createTime;
    private Date lastUsedTime;
    private Date revokedTime;

    @JsonProperty("scopes")
    public List<String> scopeList() {
        return scopes == null || scopes.isEmpty() ? List.of() : Arrays.asList(scopes.split(","));
    }
}
