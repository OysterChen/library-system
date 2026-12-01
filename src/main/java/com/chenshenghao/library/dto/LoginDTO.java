package com.chenshenghao.library.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
@Schema(description = "登录请求")
public class LoginDTO {

    @Schema(description = "账号：管理员 admin，读者用读者证号", example = "R2024001")
    @NotBlank(message = "请输入账号")
    private String username;

    @Schema(description = "密码", example = "123456")
    @NotBlank(message = "请输入密码")
    private String password;
}
