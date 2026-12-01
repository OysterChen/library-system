package com.chenshenghao.library.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.chenshenghao.library.common.Result;
import com.chenshenghao.library.dto.BookDTO;
import com.chenshenghao.library.entity.Book;
import com.chenshenghao.library.service.BookService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 图书接口
 */
@RestController
@RequestMapping("/api/books")
@RequiredArgsConstructor
public class BookController {

    private final BookService bookService;

    /**
     * 分页查询
     * GET /api/books?pageNum=1&pageSize=10&title=Java&category=计算机
     */
    @GetMapping
    public Result<IPage<Book>> page(@RequestParam(defaultValue = "1") long pageNum,
                                    @RequestParam(defaultValue = "10") long pageSize,
                                    @RequestParam(required = false) String title,
                                    @RequestParam(required = false) String category) {
        return Result.success(bookService.pageBooks(pageNum, pageSize, title, category));
    }

    /**
     * 详情
     * GET /api/books/1
     */
    @GetMapping("/{id}")
    public Result<Book> detail(@PathVariable Long id) {
        return Result.success(bookService.getBook(id));
    }

    /**
     * 新增
     * POST /api/books
     */
    @PostMapping
    public Result<Long> create(@Valid @RequestBody BookDTO dto) {
        return Result.success(bookService.createBook(dto));
    }

    /**
     * 修改
     * PUT /api/books/1
     */
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody BookDTO dto) {
        bookService.updateBook(id, dto);
        return Result.success();
    }

    /**
     * 删除（逻辑删除）
     * DELETE /api/books/1
     */
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        bookService.deleteBook(id);
        return Result.success();
    }
}
