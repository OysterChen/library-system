package com.chenshenghao.library.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 借书入参
 */
@Data
public class BorrowDTO {

    @NotNull(message = "图书 ID 不能为空")
    private Long bookId;

    @NotNull(message = "读者 ID 不能为空")
    private Long readerId;
}
