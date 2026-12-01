package com.chenshenghao.library.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.chenshenghao.library.common.Result;
import com.chenshenghao.library.dto.BorrowDTO;
import com.chenshenghao.library.entity.BorrowRecord;
import com.chenshenghao.library.service.BorrowService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 借还书接口
 */
@RestController
@RequestMapping("/api/borrows")
@RequiredArgsConstructor
public class BorrowController {

    private final BorrowService borrowService;

    /**
     * 借书
     * POST /api/borrows
     * {"bookId": 3, "readerId": 1}
     */
    @PostMapping
    public Result<Long> borrow(@Valid @RequestBody BorrowDTO dto) {
        return Result.success(borrowService.borrow(dto));
    }

    /**
     * 还书
     * PUT /api/borrows/1/return
     */
    @PutMapping("/{id}/return")
    public Result<Void> returnBook(@PathVariable Long id) {
        borrowService.returnBook(id);
        return Result.success();
    }

    /**
     * 借阅记录分页
     * GET /api/borrows?readerId=1&status=0
     */
    @GetMapping
    public Result<IPage<BorrowRecord>> page(@RequestParam(defaultValue = "1") long pageNum,
                                            @RequestParam(defaultValue = "10") long pageSize,
                                            @RequestParam(required = false) Long readerId,
                                            @RequestParam(required = false) Integer status) {
        return Result.success(borrowService.pageRecords(pageNum, pageSize, readerId, status));
    }
}
