package moon.yukiss.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ResetPasswordRequest {
    @NotBlank(message = "重置链接不完整")
    @Size(max = 100, message = "重置链接不正确")
    private String token;

    @NotBlank(message = "请输入新密码")
    @Size(min = 8, max = 72, message = "新密码长度需要在 8 到 72 位之间")
    private String newPassword;
}
