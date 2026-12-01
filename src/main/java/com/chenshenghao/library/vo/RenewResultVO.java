package com.chenshenghao.library.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 续借结果：告诉前端新的应还时间和剩余续借次数。
 */
@Data
@AllArgsConstructor
@Schema(description = "续借结果")
public class RenewResultVO {

    @Schema(description = "借阅记录 id")
    private Long recordId;

    @Schema(description = "续借后的应还时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime dueTime;

    @Schema(description = "已续借次数")
    private Integer renewCount;

    @Schema(description = "还能续借几次")
    private Integer renewTimesLeft;
}
