package com.chenshenghao.library.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.chenshenghao.library.common.Result;
import com.chenshenghao.library.dto.BorrowDTO;
import com.chenshenghao.library.service.BorrowService;
import com.chenshenghao.library.vo.BorrowRecordVO;
import com.chenshenghao.library.vo.RenewResultVO;
import com.chenshenghao.library.vo.ReturnResultVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 借还书接口
 */
@Tag(name = "02. 借阅管理", description = "借书、还书、借阅记录与逾期查询")
@RestController
@RequestMapping("/api/borrows")
@RequiredArgsConstructor
public class BorrowController {

    private final BorrowService borrowService;

    @Operation(summary = "借书",
            description = "校验读者状态、图书库存、是否重复借阅；扣库存与写记录在同一事务中")
    @PostMapping
    public Result<Long> borrow(@Valid @RequestBody BorrowDTO dto) {
        return Result.success(borrowService.borrow(dto));
    }

    @Operation(summary = "还书",
            description = "按借阅记录 id 归还，重复归还会被拒绝；返回是否逾期及逾期天数")
    @PutMapping("/{id}/return")
    public Result<ReturnResultVO> returnBook(@Parameter(description = "借阅记录 id") @PathVariable Long id) {
        return Result.success(borrowService.returnBook(id));
    }

    @Operation(summary = "借阅记录分页",
            description = "可按读者 id、状态（0 借阅中 / 1 已归还）过滤；每条记录带书名、读者名、"
                    + "逾期标记、逾期天数与剩余天数。overdueOnly=true 只看当前逾期未归还的记录")
    @GetMapping
    public Result<IPage<BorrowRecordVO>> page(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") long pageNum,
            @Parameter(description = "每页条数") @RequestParam(defaultValue = "10") long pageSize,
            @Parameter(description = "读者 id") @RequestParam(required = false) Long readerId,
            @Parameter(description = "状态：0 借阅中，1 已归还") @RequestParam(required = false) Integer status,
            @Parameter(description = "只看逾期未还") @RequestParam(required = false) Boolean overdueOnly) {
        return Result.success(borrowService.pageRecords(pageNum, pageSize, readerId, status, overdueOnly));
    }

    @Operation(summary = "续借",
            description = "借阅中且未逾期的记录可续借，应还时间在原到期日基础上顺延 30 天；"
                    + "每笔最多续借 1 次，已逾期需先归还")
    @PutMapping("/{id}/renew")
    public Result<RenewResultVO> renew(@Parameter(description = "借阅记录 id") @PathVariable Long id) {
        return Result.success(borrowService.renew(id));
    }

    @Operation(summary = "逾期数量统计", description = "当前逾期未归还的记录数，可用于首页角标")
    @GetMapping("/overdue/count")
    public Result<Long> countOverdue() {
        return Result.success(borrowService.countOverdue());
    }
}
