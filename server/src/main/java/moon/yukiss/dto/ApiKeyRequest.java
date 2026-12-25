package moon.yukiss.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class ApiKeyRequest {
    @NotBlank(message = "请给密钥起个名字")
    @Size(max = 40, message = "名字不能超过 40 个字符")
    private String name;

    private List<String> scopes;
}
