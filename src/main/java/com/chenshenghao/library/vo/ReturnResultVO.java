package com.chenshenghao.library.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 还书结果：告诉前端这次归还是否逾期、逾期几天。
 */
@Data
@AllArgsConstructor
@Schema(description = "还书结果")
public class ReturnResultVO {

    @Schema(description = "借阅记录 id")
    private Long recordId;

    @Schema(description = "是否逾期归还")
    private Boolean overdue;

    @Schema(description = "逾期天数，未逾期为 0")
    private Long overdueDays;
}
