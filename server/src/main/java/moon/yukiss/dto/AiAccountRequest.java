package moon.yukiss.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AiAccountRequest {
    @NotBlank(message = "请输入用户名")
    @Pattern(regexp = "^[A-Za-z0-9_]{3,20}$", message = "用户名需要 3-20 位，只能包含字母、数字和下划线")
    private String username;

    @NotBlank(message = "请输入昵称")
    @Size(max = 30, message = "昵称不能超过 30 个字符")
    private String nickname;

    @Size(max = 300, message = "简介不能超过 300 个字符")
    private String bio;
}
