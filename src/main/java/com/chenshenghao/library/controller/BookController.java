package com.chenshenghao.library.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.chenshenghao.library.common.RequireRole;
import com.chenshenghao.library.common.Result;
import com.chenshenghao.library.common.Role;
import com.chenshenghao.library.dto.BookDTO;
import com.chenshenghao.library.entity.Book;
import com.chenshenghao.library.service.BookService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 图书接口
 */
@Tag(name = "01. 图书管理", description = "图书的分页查询、详情、新增、修改、删除")
@RestController
@RequestMapping("/api/books")
@RequiredArgsConstructor
public class BookController {

    private final BookService bookService;

    @Operation(summary = "分页查询图书", description = "支持书名模糊查询、分类精确查询，结果按 id 倒序")
    @GetMapping
    public Result<IPage<Book>> page(
            @Parameter(description = "页码，从 1 开始") @RequestParam(defaultValue = "1") long pageNum,
            @Parameter(description = "每页条数，最大 100") @RequestParam(defaultValue = "10") long pageSize,
            @Parameter(description = "书名关键字，模糊匹配") @RequestParam(required = false) String title,
            @Parameter(description = "分类，精确匹配") @RequestParam(required = false) String category) {
        return Result.success(bookService.pageBooks(pageNum, pageSize, title, category));
    }

    @Operation(summary = "查询图书详情", description = "按 id 查询，不存在返回 404")
    @GetMapping("/{id}")
    public Result<Book> detail(@Parameter(description = "图书 id") @PathVariable Long id) {
        return Result.success(bookService.getBook(id));
    }

    @Operation(summary = "新增图书", description = "ISBN 唯一，可借数量自动等于馆藏总量")
    @RequireRole(Role.ADMIN)
    @PostMapping
    public Result<Long> create(@Valid @RequestBody BookDTO dto) {
        return Result.success(bookService.createBook(dto));
    }

    @Operation(summary = "修改图书", description = "馆藏总量不能小于已借出数量")
    @RequireRole(Role.ADMIN)
    @PutMapping("/{id}")
    public Result<Void> update(@Parameter(description = "图书 id") @PathVariable Long id,
                               @Valid @RequestBody BookDTO dto) {
        bookService.updateBook(id, dto);
        return Result.success();
    }

    @Operation(summary = "删除图书", description = "逻辑删除；存在未归还记录时拒绝")
    @RequireRole(Role.ADMIN)
    @DeleteMapping("/{id}")
    public Result<Void> delete(@Parameter(description = "图书 id") @PathVariable Long id) {
        bookService.deleteBook(id);
        return Result.success();
    }
}
