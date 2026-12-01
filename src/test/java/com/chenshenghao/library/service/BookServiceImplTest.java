package com.chenshenghao.library.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.chenshenghao.library.common.BusinessException;
import com.chenshenghao.library.dto.BookDTO;
import com.chenshenghao.library.entity.Book;
import com.chenshenghao.library.mapper.BookMapper;
import com.chenshenghao.library.mapper.BorrowRecordMapper;
import com.chenshenghao.library.service.impl.BookServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * 图书业务单元测试。
 *
 * BookServiceImpl 继承了 MyBatis-Plus 的 ServiceImpl，通用 CRUD 走的是 baseMapper，
 * 这个字段是父类的 protected 属性，只能用 ReflectionTestUtils 反射塞进去。
 */
@ExtendWith(MockitoExtension.class)
class BookServiceImplTest {

    @Mock
    private BookMapper bookMapper;

    @Mock
    private BorrowRecordMapper borrowRecordMapper;

    @InjectMocks
    private BookServiceImpl bookService;

    @BeforeEach
    void setUp() {
        // 把 mock 的 mapper 塞进父类 ServiceImpl 的 baseMapper 字段
        ReflectionTestUtils.setField(bookService, "baseMapper", bookMapper);
    }

    private BookDTO dto(String isbn, int totalStock) {
        BookDTO d = new BookDTO();
        d.setIsbn(isbn);
        d.setTitle("测试图书");
        d.setAuthor("作者");
        d.setCategory("计算机");
        d.setTotalStock(totalStock);
        return d;
    }

    @Test
    @DisplayName("新增成功：可借数量自动等于馆藏总量")
    void create_success() {
        when(bookMapper.selectCount(any(Wrapper.class))).thenReturn(0L);
        when(bookMapper.insert(any(Book.class))).thenReturn(1);

        bookService.createBook(dto("9787000000001", 5));

        ArgumentCaptor<Book> captor = ArgumentCaptor.forClass(Book.class);
        verify(bookMapper).insert(captor.capture());
        Book saved = captor.getValue();

        assertEquals("9787000000001", saved.getIsbn());
        assertEquals(5, saved.getTotalStock());
        assertEquals(5, saved.getAvailableStock(), "新书可借数量必须等于总量");
    }

    @Test
    @DisplayName("新增失败：ISBN 已存在")
    void create_duplicate_isbn() {
        when(bookMapper.selectCount(any(Wrapper.class))).thenReturn(1L);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> bookService.createBook(dto("9787111213826", 1)));

        assertTrue(ex.getMessage().contains("ISBN 已存在"));
        verify(bookMapper, never()).insert(any(Book.class));
    }

    @Test
    @DisplayName("修改失败：新总量小于已借出数量")
    void update_total_less_than_borrowed() {
        // 原书：总量 5，可借 2 → 已借出 3 本
        Book old = new Book();
        old.setId(1L);
        old.setIsbn("9787111213826");
        old.setTotalStock(5);
        old.setAvailableStock(2);
        when(bookMapper.selectById(1L)).thenReturn(old);

        // 想把总量改成 2，比已借出的 3 还少
        BusinessException ex = assertThrows(BusinessException.class,
                () -> bookService.updateBook(1L, dto("9787111213826", 2)));

        assertTrue(ex.getMessage().contains("已借出"));
        verify(bookMapper, never()).updateById(any(Book.class));
    }

    @Test
    @DisplayName("修改成功：可借数量 = 新总量 - 已借出数量")
    void update_success() {
        Book old = new Book();
        old.setId(1L);
        old.setIsbn("9787111213826");
        old.setTotalStock(5);
        old.setAvailableStock(2); // 已借出 3
        when(bookMapper.selectById(1L)).thenReturn(old);
        when(bookMapper.selectCount(any(Wrapper.class))).thenReturn(0L);
        when(bookMapper.updateById(any(Book.class))).thenReturn(1);

        bookService.updateBook(1L, dto("9787111213826", 10));

        ArgumentCaptor<Book> captor = ArgumentCaptor.forClass(Book.class);
        verify(bookMapper).updateById(captor.capture());
        Book updated = captor.getValue();

        assertEquals(10, updated.getTotalStock());
        assertEquals(7, updated.getAvailableStock(), "10 - 已借出3 = 7");
    }

    @Test
    @DisplayName("删除失败：书还有未归还记录")
    void delete_has_borrowing() {
        Book book = new Book();
        book.setId(3L);
        book.setTitle("Java 并发编程实战");
        when(bookMapper.selectById(3L)).thenReturn(book);
        when(borrowRecordMapper.selectCount(any(Wrapper.class))).thenReturn(2L);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> bookService.deleteBook(3L));

        assertTrue(ex.getMessage().contains("未归还"));
        verify(bookMapper, never()).deleteById(anyLong());
    }

    @Test
    @DisplayName("删除成功：调用 deleteById，由 @TableLogic 转成 UPDATE deleted=1")
    void delete_success() {
        Book book = new Book();
        book.setId(3L);
        when(bookMapper.selectById(3L)).thenReturn(book);
        when(borrowRecordMapper.selectCount(any(Wrapper.class))).thenReturn(0L);
        when(bookMapper.deleteById(3L)).thenReturn(1);

        bookService.deleteBook(3L);

        verify(bookMapper, times(1)).deleteById(3L);
    }

    @Test
    @DisplayName("查详情：id 不存在抛 404")
    void get_not_found() {
        when(bookMapper.selectById(999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> bookService.getBook(999L));

        assertEquals(404, ex.getCode());
    }
}
