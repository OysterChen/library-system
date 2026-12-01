package com.chenshenghao.library.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.chenshenghao.library.common.BusinessException;
import com.chenshenghao.library.dto.BookDTO;
import com.chenshenghao.library.entity.Book;
import com.chenshenghao.library.entity.BorrowRecord;
import com.chenshenghao.library.mapper.BookMapper;
import com.chenshenghao.library.mapper.BorrowRecordMapper;
import com.chenshenghao.library.service.BookService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class BookServiceImpl extends ServiceImpl<BookMapper, Book> implements BookService {

    private final BorrowRecordMapper borrowRecordMapper;

    @Override
    public IPage<Book> pageBooks(long pageNum, long pageSize, String title, String category) {
        Page<Book> page = new Page<>(pageNum, pageSize);

        LambdaQueryWrapper<Book> wrapper = new LambdaQueryWrapper<>();
        // 有值才拼条件，避免 SQL 变成 like '%%'
        wrapper.like(StringUtils.hasText(title), Book::getTitle, title)
                .eq(StringUtils.hasText(category), Book::getCategory, category)
                .orderByDesc(Book::getId);

        return this.page(page, wrapper);
    }

    @Override
    public Book getBook(Long id) {
        Book book = this.getById(id);
        if (book == null) {
            throw new BusinessException(404, "图书不存在：id=" + id);
        }
        return book;
    }

    @Override
    public Long createBook(BookDTO dto) {
        // 穿透逻辑删除查重：已删除的 ISBN 仍占用数据库唯一索引
        long sameIsbn = baseMapper.countByIsbnIgnoreLogicDelete(dto.getIsbn());
        if (sameIsbn > 0) {
            throw new BusinessException("ISBN 已存在（含已删除的图书）：" + dto.getIsbn());
        }

        Book book = new Book();
        BeanUtils.copyProperties(dto, book);
        // 新书全部可借
        book.setAvailableStock(dto.getTotalStock());
        this.save(book);
        return book.getId();
    }

    @Override
    public void updateBook(Long id, BookDTO dto) {
        Book old = this.getBook(id);

        // ISBN 没变就不用查重；变了才检查是否被占用
        if (!dto.getIsbn().equals(old.getIsbn())) {
            long sameIsbn = baseMapper.countByIsbnIgnoreLogicDelete(dto.getIsbn());
            if (sameIsbn > 0) {
                throw new BusinessException("ISBN 已被占用（含已删除的图书）：" + dto.getIsbn());
            }
        }

        // 已借出数量 = 原总量 - 原可借量，修改总量时不能把已借出的书"改没了"
        int borrowed = old.getTotalStock() - old.getAvailableStock();
        if (dto.getTotalStock() < borrowed) {
            throw new BusinessException("馆藏总量不能小于已借出数量（当前已借出 " + borrowed + " 本）");
        }

        Book book = new Book();
        book.setId(id);
        BeanUtils.copyProperties(dto, book);
        book.setAvailableStock(dto.getTotalStock() - borrowed);
        this.updateById(book);
    }

    @Override
    public void deleteBook(Long id) {
        this.getBook(id);

        // 还有没还的书，不让删，否则借阅记录指向一本"不存在"的书
        Long borrowing = borrowRecordMapper.selectCount(new LambdaQueryWrapper<BorrowRecord>()
                .eq(BorrowRecord::getBookId, id)
                .eq(BorrowRecord::getStatus, 0));
        if (borrowing > 0) {
            throw new BusinessException("该书还有 " + borrowing + " 本未归还，不能删除");
        }

        // @TableLogic 生效，这里是 UPDATE book SET deleted = 1
        this.removeById(id);
    }
}
