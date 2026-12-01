package com.chenshenghao.library.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.IService;
import com.chenshenghao.library.dto.BookDTO;
import com.chenshenghao.library.entity.Book;

/**
 * 图书业务接口
 */
public interface BookService extends IService<Book> {

    /**
     * 条件分页查询：书名模糊 + 分类精确
     */
    IPage<Book> pageBooks(long pageNum, long pageSize, String title, String category);

    /**
     * 按 id 查，查不到抛 BusinessException
     */
    Book getBook(Long id);

    /**
     * 新增图书
     *
     * @return 新图书 id
     */
    Long createBook(BookDTO dto);

    /**
     * 修改图书（isbn 唯一、库存不能小于已借出数）
     */
    void updateBook(Long id, BookDTO dto);

    /**
     * 删除图书（逻辑删除；有未归还记录时不允许删）
     */
    void deleteBook(Long id);
}
