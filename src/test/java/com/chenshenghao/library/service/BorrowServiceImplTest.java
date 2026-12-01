package com.chenshenghao.library.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chenshenghao.library.common.BusinessException;
import com.chenshenghao.library.dto.BorrowDTO;
import com.chenshenghao.library.entity.Book;
import com.chenshenghao.library.entity.BorrowRecord;
import com.chenshenghao.library.entity.Reader;
import com.chenshenghao.library.mapper.BookMapper;
import com.chenshenghao.library.mapper.BorrowRecordMapper;
import com.chenshenghao.library.mapper.ReaderMapper;
import com.chenshenghao.library.service.impl.BorrowServiceImpl;
import com.chenshenghao.library.vo.BorrowRecordVO;
import com.chenshenghao.library.vo.RenewResultVO;
import com.chenshenghao.library.vo.ReturnResultVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * 借还书业务单元测试。
 *
 * 用 Mockito 把三个 Mapper 全部 mock 掉，不启动 Spring、不连数据库，
 * 所以跑得飞快（毫秒级），可以在每次提交前都跑一遍。
 *
 * 覆盖的核心分支：借书成功 / 库存不足 / 重复借阅 / 读者不存在 / 读者禁用 /
 * 还书成功 / 重复还书
 */
@ExtendWith(MockitoExtension.class)
class BorrowServiceImplTest {

    @Mock
    private BookMapper bookMapper;

    @Mock
    private ReaderMapper readerMapper;

    @Mock
    private BorrowRecordMapper borrowRecordMapper;

    @InjectMocks
    private BorrowServiceImpl borrowService;

    // ---------- 测试数据构造 ----------

    private Reader normalReader() {
        Reader r = new Reader();
        r.setId(1L);
        r.setName("张三");
        r.setStatus(1);
        return r;
    }

    private Book book() {
        Book b = new Book();
        b.setId(3L);
        b.setTitle("Java 并发编程实战");
        b.setTotalStock(2);
        b.setAvailableStock(2);
        return b;
    }

    private BorrowDTO dto(Long bookId, Long readerId) {
        BorrowDTO d = new BorrowDTO();
        d.setBookId(bookId);
        d.setReaderId(readerId);
        return d;
    }

    // ---------- 用例 ----------

    @Test
    @DisplayName("借书成功：扣库存 + 写记录，借阅状态为借阅中，应还时间 = 30 天后")
    void borrow_success() {
        when(readerMapper.selectById(1L)).thenReturn(normalReader());
        when(bookMapper.selectById(3L)).thenReturn(book());
        when(borrowRecordMapper.selectCount(any(Wrapper.class))).thenReturn(0L);
        when(bookMapper.deductStock(3L)).thenReturn(1);

        borrowService.borrow(dto(3L, 1L));

        // 断言：库存被扣
        verify(bookMapper, times(1)).deductStock(3L);

        // 断言：写入的借阅记录内容正确
        ArgumentCaptor<BorrowRecord> captor = ArgumentCaptor.forClass(BorrowRecord.class);
        verify(borrowRecordMapper).insert(captor.capture());
        BorrowRecord saved = captor.getValue();

        assertEquals(3L, saved.getBookId());
        assertEquals(1L, saved.getReaderId());
        assertEquals(0, saved.getStatus(), "状态应为 0 借阅中");
        assertNotNull(saved.getBorrowTime());
        assertNotNull(saved.getDueTime());
        // 应还时间应该在 29~30 天之后（避免秒级误差）
        assertTrue(saved.getDueTime().isAfter(LocalDateTime.now().plusDays(29)));
        assertTrue(saved.getDueTime().isBefore(LocalDateTime.now().plusDays(31)));
    }

    @Test
    @DisplayName("库存不足：扣库存返回 0，抛业务异常，且不能写借阅记录")
    void borrow_out_of_stock() {
        when(readerMapper.selectById(1L)).thenReturn(normalReader());
        when(bookMapper.selectById(3L)).thenReturn(book());
        when(borrowRecordMapper.selectCount(any(Wrapper.class))).thenReturn(0L);
        // 模拟被别的线程抢光：影响行数 0
        when(bookMapper.deductStock(3L)).thenReturn(0);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> borrowService.borrow(dto(3L, 1L)));

        assertTrue(ex.getMessage().contains("库存不足"));
        // 关键断言：库存没扣成，就绝不能有借阅记录
        verify(borrowRecordMapper, never()).insert(any(BorrowRecord.class));
    }

    @Test
    @DisplayName("重复借阅：同一读者对同一本书已有未还记录，直接拒绝，不碰库存")
    void borrow_duplicate() {
        when(readerMapper.selectById(1L)).thenReturn(normalReader());
        when(bookMapper.selectById(3L)).thenReturn(book());
        // 已存在一条 借阅中 的记录
        when(borrowRecordMapper.selectCount(any(Wrapper.class))).thenReturn(1L);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> borrowService.borrow(dto(3L, 1L)));

        assertTrue(ex.getMessage().contains("尚未归还"));
        // 关键断言：校验失败时不能去扣库存
        verify(bookMapper, never()).deductStock(anyLong());
        verify(borrowRecordMapper, never()).insert(any(BorrowRecord.class));
    }

    @Test
    @DisplayName("读者不存在：抛 404 业务异常")
    void borrow_reader_not_found() {
        when(readerMapper.selectById(999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> borrowService.borrow(dto(3L, 999L)));

        assertEquals(404, ex.getCode());
        verify(bookMapper, never()).deductStock(anyLong());
    }

    @Test
    @DisplayName("读者被禁用：拒绝借书")
    void borrow_reader_disabled() {
        Reader disabled = normalReader();
        disabled.setStatus(0);
        when(readerMapper.selectById(1L)).thenReturn(disabled);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> borrowService.borrow(dto(3L, 1L)));

        assertTrue(ex.getMessage().contains("禁用"));
        verify(bookMapper, never()).deductStock(anyLong());
    }

    @Test
    @DisplayName("还书成功：记录状态改为已归还，库存回补")
    void return_success() {
        BorrowRecord record = new BorrowRecord();
        record.setId(1L);
        record.setBookId(3L);
        record.setStatus(0);
        when(borrowRecordMapper.selectById(1L)).thenReturn(record);
        when(bookMapper.restoreStock(3L)).thenReturn(1);

        borrowService.returnBook(1L);

        ArgumentCaptor<BorrowRecord> captor = ArgumentCaptor.forClass(BorrowRecord.class);
        verify(borrowRecordMapper).updateById(captor.capture());
        assertEquals(1, captor.getValue().getStatus(), "状态应为 1 已归还");
        assertNotNull(captor.getValue().getReturnTime(), "应写入归还时间");

        verify(bookMapper, times(1)).restoreStock(3L);
    }

    @Test
    @DisplayName("重复还书：记录已是已归还状态，拒绝，不重复加库存")
    void return_already_returned() {
        BorrowRecord record = new BorrowRecord();
        record.setId(1L);
        record.setBookId(3L);
        record.setStatus(1);
        when(borrowRecordMapper.selectById(1L)).thenReturn(record);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> borrowService.returnBook(1L));

        assertTrue(ex.getMessage().contains("已归还"));
        verify(bookMapper, never()).restoreStock(anyLong());
    }

    @Test
    @DisplayName("还书记录不存在：抛 404")
    void return_record_not_found() {
        when(borrowRecordMapper.selectById(999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> borrowService.returnBook(999L));

        assertEquals(404, ex.getCode());
    }

    // ---------- 逾期计算 ----------

    @Test
    @DisplayName("按时归还：返回 overdue=false，逾期天数为 0")
    void return_on_time_no_overdue() {
        BorrowRecord record = new BorrowRecord();
        record.setId(1L);
        record.setBookId(3L);
        record.setStatus(0);
        record.setDueTime(LocalDateTime.now().plusDays(10));
        when(borrowRecordMapper.selectById(1L)).thenReturn(record);
        when(bookMapper.restoreStock(3L)).thenReturn(1);

        ReturnResultVO result = borrowService.returnBook(1L);

        assertFalse(result.getOverdue());
        assertEquals(0, result.getOverdueDays());
    }

    @Test
    @DisplayName("逾期归还未还的书：返回实际逾期天数，并回补库存")
    void return_late_reports_overdue_days() {
        BorrowRecord record = new BorrowRecord();
        record.setId(1L);
        record.setBookId(3L);
        record.setStatus(0);
        record.setDueTime(LocalDateTime.now().minusDays(4));
        when(borrowRecordMapper.selectById(1L)).thenReturn(record);
        when(bookMapper.restoreStock(3L)).thenReturn(1);

        ReturnResultVO result = borrowService.returnBook(1L);

        assertTrue(result.getOverdue());
        assertEquals(4, result.getOverdueDays());
        verify(bookMapper).restoreStock(3L);
    }

    @Test
    @DisplayName("借阅记录分页：批量补书名与读者名，并计算逾期字段")
    void pageRecords_fillsNamesAndOverdue() {
        BorrowRecord overdue = new BorrowRecord();
        overdue.setId(1L);
        overdue.setBookId(3L);
        overdue.setReaderId(1L);
        overdue.setStatus(0);
        overdue.setDueTime(LocalDateTime.now().minusDays(2));

        Page<BorrowRecord> page = new Page<>(1, 10);
        page.setRecords(List.of(overdue));
        page.setTotal(1);
        when(borrowRecordMapper.selectPage(any(Page.class), any(Wrapper.class))).thenReturn(page);
        when(bookMapper.selectByIds(any())).thenReturn(List.of(book()));
        when(readerMapper.selectByIds(any())).thenReturn(List.of(normalReader()));

        IPage<BorrowRecordVO> result = borrowService.pageRecords(1, 10, null, 0, null);

        assertEquals(1, result.getTotal());
        BorrowRecordVO vo = result.getRecords().get(0);
        assertEquals("Java 并发编程实战", vo.getBookTitle(), "书名应被批量补全");
        assertEquals("张三", vo.getReaderName(), "读者名应被批量补全");
        assertTrue(vo.getOverdue());
        assertEquals(2, vo.getOverdueDays());
        assertEquals(0, vo.getRemainingDays());
    }

    // ---------- 续借 ----------

    private BorrowRecord activeRecord(int renewCount, LocalDateTime dueTime) {
        BorrowRecord r = new BorrowRecord();
        r.setId(1L);
        r.setBookId(3L);
        r.setReaderId(1L);
        r.setStatus(0);
        r.setRenewCount(renewCount);
        r.setDueTime(dueTime);
        return r;
    }

    @Test
    @DisplayName("续借成功：应还时间在原到期日基础上顺延 30 天，续借次数 +1")
    void renew_success() {
        LocalDateTime due = LocalDateTime.now().plusDays(10);
        when(borrowRecordMapper.selectById(1L)).thenReturn(activeRecord(0, due));
        when(borrowRecordMapper.renewOnce(eq(1L), any(LocalDateTime.class), eq(0))).thenReturn(1);

        RenewResultVO result = borrowService.renew(1L);

        assertEquals(due.plusDays(30), result.getDueTime(), "应从原到期日顺延，而不是从今天起算");
        assertEquals(1, result.getRenewCount());
        assertEquals(0, result.getRenewTimesLeft());
    }

    @Test
    @DisplayName("已逾期的记录不能续借，提示逾期天数")
    void renew_reject_overdue() {
        when(borrowRecordMapper.selectById(1L)).thenReturn(activeRecord(0, LocalDateTime.now().minusDays(3)));

        BusinessException ex = assertThrows(BusinessException.class, () -> borrowService.renew(1L));

        assertTrue(ex.getMessage().contains("逾期"));
        assertTrue(ex.getMessage().contains("3"));
        verify(borrowRecordMapper, never()).renewOnce(anyLong(), any(), any());
    }

    @Test
    @DisplayName("已归还的记录不能续借")
    void renew_reject_returned() {
        BorrowRecord r = activeRecord(0, LocalDateTime.now().plusDays(5));
        r.setStatus(1);
        when(borrowRecordMapper.selectById(1L)).thenReturn(r);

        BusinessException ex = assertThrows(BusinessException.class, () -> borrowService.renew(1L));

        assertTrue(ex.getMessage().contains("已归还"));
        verify(borrowRecordMapper, never()).renewOnce(anyLong(), any(), any());
    }

    @Test
    @DisplayName("已达续借上限不能再次续借")
    void renew_reject_limit() {
        when(borrowRecordMapper.selectById(1L)).thenReturn(activeRecord(1, LocalDateTime.now().plusDays(5)));

        BusinessException ex = assertThrows(BusinessException.class, () -> borrowService.renew(1L));

        assertTrue(ex.getMessage().contains("最多续借"));
        verify(borrowRecordMapper, never()).renewOnce(anyLong(), any(), any());
    }

    @Test
    @DisplayName("乐观锁未命中（并发续借/刚被归还）时拒绝，不重复顺延")
    void renew_reject_when_concurrent_update_lost() {
        when(borrowRecordMapper.selectById(1L)).thenReturn(activeRecord(0, LocalDateTime.now().plusDays(5)));
        when(borrowRecordMapper.renewOnce(anyLong(), any(), any())).thenReturn(0);

        BusinessException ex = assertThrows(BusinessException.class, () -> borrowService.renew(1L));

        assertTrue(ex.getMessage().contains("刷新"));
    }

    @Test
    @DisplayName("续借不存在的记录抛 404")
    void renew_record_not_found() {
        when(borrowRecordMapper.selectById(999L)).thenReturn(null);

        BusinessException ex = assertThrows(BusinessException.class, () -> borrowService.renew(999L));

        assertEquals(404, ex.getCode());
    }
}
