package com.chenshenghao.library.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 借书入参。
 *
 * readerId 故意不加 @NotNull：
 * 读者自己借书时后端直接取 token 里的 readerId，前端根本不用传；
 * 只有管理员代借才必须指定读者，这条规则在 Controller 里按角色判断。
 * 如果这里硬性 @NotNull，@Valid 会在参数绑定阶段就把它拦下来，
 * 轮不到 Controller 去补值。
 */
@Data
@Schema(description = "借书请求")
public class BorrowDTO {

    @Schema(description = "图书 id", example = "1")
    @NotNull(message = "图书 ID 不能为空")
    private Long bookId;

    @Schema(description = "读者 id：管理员代借时必填，读者本人借书可省略（取登录身份）")
    private Long readerId;
}
