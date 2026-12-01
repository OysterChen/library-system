package com.chenshenghao.library.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.chenshenghao.library.common.Result;
import com.chenshenghao.library.dto.BorrowDTO;
import com.chenshenghao.library.entity.BorrowRecord;
import com.chenshenghao.library.service.BorrowService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 借还书接口
 */
@Tag(name = "02. 借阅管理", description = "借书、还书与借阅记录查询")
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

    @Operation(summary = "还书", description = "按借阅记录 id 归还，重复归还会被拒绝")
    @PutMapping("/{id}/return")
    public Result<Void> returnBook(@Parameter(description = "借阅记录 id") @PathVariable Long id) {
        borrowService.returnBook(id);
        return Result.success();
    }

    @Operation(summary = "借阅记录分页", description = "可按读者 id、状态（0 借阅中 / 1 已归还）过滤")
    @GetMapping
    public Result<IPage<BorrowRecord>> page(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") long pageNum,
            @Parameter(description = "每页条数") @RequestParam(defaultValue = "10") long pageSize,
            @Parameter(description = "读者 id") @RequestParam(required = false) Long readerId,
            @Parameter(description = "状态：0 借阅中，1 已归还") @RequestParam(required = false) Integer status) {
        return Result.success(borrowService.pageRecords(pageNum, pageSize, readerId, status));
    }
}
