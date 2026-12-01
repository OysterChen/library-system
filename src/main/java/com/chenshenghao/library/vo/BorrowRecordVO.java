package com.chenshenghao.library.vo;

import com.chenshenghao.library.entity.BorrowRecord;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 借阅记录展示对象。
 *
 * 不直接把计算字段加到实体上的原因：
 * 实体对应数据库表，overdueDays 这类字段并不入表，
 * 混进去之后既要在 SQL 里排除，又会让实体职责变糊。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Schema(description = "借阅记录（含书名、读者名与逾期信息）")
public class BorrowRecordVO extends BorrowRecord {

    @Schema(description = "书名")
    private String bookTitle;

    @Schema(description = "读者姓名")
    private String readerName;

    @Schema(description = "是否逾期")
    private Boolean overdue;

    @Schema(description = "逾期天数，未逾期为 0")
    private Long overdueDays;

    @Schema(description = "距应还还剩天数，已逾期为 0")
    private Long remainingDays;

    @Schema(description = "是否可续借（借阅中、未逾期且未达续借上限）")
    private Boolean renewable;
}
