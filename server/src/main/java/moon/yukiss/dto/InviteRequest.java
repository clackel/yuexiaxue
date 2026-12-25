package moon.yukiss.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class InviteRequest {
    @Size(max = 60, message = "备注不能超过 60 个字符")
    private String note;

    @Min(value = 1, message = "有效期至少 1 天")
    @Max(value = 365, message = "有效期最多 365 天")
    private int days = 7;
}
