package com.chenshenghao.library.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 修改自己的登录密码。
 */
@Data
@Schema(description = "修改密码请求")
public class ChangePasswordDTO {

    @Schema(description = "当前密码", example = "123456")
    @NotBlank(message = "请输入当前密码")
    private String oldPassword;

    /**
     * 只卡长度不卡复杂度：课程演示环境里 123456 就是初始密码，
     * 卡得太严会让「先登录再改密码」的流程根本跑不起来。
     * 真实系统这里应加「至少 8 位 + 字母数字混合 + 不与用户名相同」。
     */
    @Schema(description = "新密码，6~20 位", example = "abc12345")
    @NotBlank(message = "请输入新密码")
    @Size(min = 6, max = 20, message = "新密码长度需在 6~20 位之间")
    private String newPassword;
}
