package com.chenshenghao.library.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
@Schema(description = "登录结果")
public class LoginVO {

    @Schema(description = "JWT，后续请求放在 Authorization: Bearer <token>")
    private String token;

    @Schema(description = "用户 id")
    private Long userId;

    @Schema(description = "账号（读者为读者证号）")
    private String username;

    @Schema(description = "显示名")
    private String name;

    @Schema(description = "角色：ADMIN / READER")
    private String role;

    @Schema(description = "读者 id，管理员为空")
    private Long readerId;

    @Schema(description = "token 有效期（秒）")
    private Long expiresIn;
}
