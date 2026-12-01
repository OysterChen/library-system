package com.chenshenghao.library.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.chenshenghao.library.common.BusinessException;
import com.chenshenghao.library.common.OverdueCalculator;
import com.chenshenghao.library.common.OverdueCalculator.OverdueResult;
import com.chenshenghao.library.dto.BorrowDTO;
import com.chenshenghao.library.entity.Book;
import com.chenshenghao.library.entity.BorrowRecord;
import com.chenshenghao.library.entity.Reader;
import com.chenshenghao.library.mapper.BookMapper;
import com.chenshenghao.library.mapper.BorrowRecordMapper;
import com.chenshenghao.library.mapper.ReaderMapper;
import com.chenshenghao.library.service.BorrowService;
import com.chenshenghao.library.vo.BorrowRecordVO;
import com.chenshenghao.library.vo.ReturnResultVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 借还书实现。
 * 核心是事务：扣库存和写记录必须一起成功或一起失败，
 * 否则会出现"库存扣了但没记录"或"有记录但库存没扣"的脏数据。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BorrowServiceImpl implements BorrowService {

    /** 借阅期限（天） */
    private static final int BORROW_DAYS = 30;

    private final BookMapper bookMapper;
    private final ReaderMapper readerMapper;
    private final BorrowRecordMapper borrowRecordMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long borrow(BorrowDTO dto) {
        Long bookId = dto.getBookId();
        Long readerId = dto.getReaderId();

        // 1. 读者存在且未被禁用
        Reader reader = readerMapper.selectById(readerId);
        if (reader == null) {
            throw new BusinessException(404, "读者不存在：id=" + readerId);
        }
        if (reader.getStatus() == null || reader.getStatus() != 1) {
            throw new BusinessException("该读者已被禁用，不能借书");
        }

        // 2. 图书存在
        Book book = bookMapper.selectById(bookId);
        if (book == null) {
            throw new BusinessException(404, "图书不存在：id=" + bookId);
        }

        // 3. 不能重复借同一本还没还的书
        Long borrowing = borrowRecordMapper.selectCount(new LambdaQueryWrapper<BorrowRecord>()
                .eq(BorrowRecord::getBookId, bookId)
                .eq(BorrowRecord::getReaderId, readerId)
                .eq(BorrowRecord::getStatus, 0));
        if (borrowing != null && borrowing > 0) {
            throw new BusinessException("该读者已借阅此书且尚未归还");
        }

        // 4. 扣库存：影响行数为 0 说明被别人抢光了
        int affected = bookMapper.deductStock(bookId);
        if (affected == 0) {
            throw new BusinessException("《" + book.getTitle() + "》库存不足，暂不可借");
        }

        // 5. 写借阅记录
        LocalDateTime now = LocalDateTime.now();
        BorrowRecord record = new BorrowRecord();
        record.setBookId(bookId);
        record.setReaderId(readerId);
        record.setBorrowTime(now);
        record.setDueTime(now.plusDays(BORROW_DAYS));
        record.setStatus(0);
        borrowRecordMapper.insert(record);

        log.info("借书成功 recordId={}, bookId={}, readerId={}", record.getId(), bookId, readerId);
        return record.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ReturnResultVO returnBook(Long recordId) {
        BorrowRecord record = borrowRecordMapper.selectById(recordId);
        if (record == null) {
            throw new BusinessException(404, "借阅记录不存在：id=" + recordId);
        }
        if (record.getStatus() != null && record.getStatus() == 1) {
            throw new BusinessException("该记录已归还，请勿重复操作");
        }

        LocalDateTime now = LocalDateTime.now();
        // 用"实际归还时间"作参照计算逾期，此时 returnTime 还没落库
        OverdueResult overdue = OverdueCalculator.calc(record.getDueTime(), now, now);

        record.setStatus(1);
        record.setReturnTime(now);
        borrowRecordMapper.updateById(record);

        int affected = bookMapper.restoreStock(record.getBookId());
        if (affected == 0) {
            // 库存已经等于总量还加不上，说明数据异常，抛异常让事务回滚
            throw new BusinessException("库存回补失败，图书数据可能异常");
        }

        if (overdue.overdue()) {
            log.warn("逾期归还 recordId={}, 逾期 {} 天", recordId, overdue.overdueDays());
        } else {
            log.info("还书成功 recordId={}, bookId={}", recordId, record.getBookId());
        }
        return new ReturnResultVO(recordId, overdue.overdue(), overdue.overdueDays());
    }

    @Override
    public IPage<BorrowRecordVO> pageRecords(long pageNum, long pageSize, Long readerId, Integer status,
                                             Boolean overdueOnly) {
        Page<BorrowRecord> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<BorrowRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(readerId != null, BorrowRecord::getReaderId, readerId)
                .eq(status != null, BorrowRecord::getStatus, status)
                .orderByDesc(BorrowRecord::getId);

        // 只看逾期：直接让 SQL 过滤（未归还 且 已过应还时间），不要查全表再在内存里挑
        if (Boolean.TRUE.equals(overdueOnly)) {
            wrapper.eq(BorrowRecord::getStatus, 0)
                    .lt(BorrowRecord::getDueTime, LocalDateTime.now());
        }

        IPage<BorrowRecord> raw = borrowRecordMapper.selectPage(page, wrapper);
        List<BorrowRecord> records = raw.getRecords();

        // 批量补书名、读者名，避免每条记录单独查一次库（N+1）
        Map<Long, String> bookTitles = batchTitles(records);
        Map<Long, String> readerNames = batchReaderNames(records);

        LocalDateTime now = LocalDateTime.now();
        List<BorrowRecordVO> vos = records.stream()
                .map(r -> toVO(r, bookTitles, readerNames, now))
                .collect(Collectors.toList());

        Page<BorrowRecordVO> result = new Page<>(raw.getCurrent(), raw.getSize(), raw.getTotal());
        result.setRecords(vos);
        return result;
    }

    @Override
    public long countOverdue() {
        Long count = borrowRecordMapper.selectCount(new LambdaQueryWrapper<BorrowRecord>()
                .eq(BorrowRecord::getStatus, 0)
                .lt(BorrowRecord::getDueTime, LocalDateTime.now()));
        return count == null ? 0 : count;
    }

    private BorrowRecordVO toVO(BorrowRecord record, Map<Long, String> bookTitles,
                                Map<Long, String> readerNames, LocalDateTime now) {
        BorrowRecordVO vo = new BorrowRecordVO();
        BeanUtils.copyProperties(record, vo);
        vo.setBookTitle(bookTitles.get(record.getBookId()));
        vo.setReaderName(readerNames.get(record.getReaderId()));

        OverdueResult calc = OverdueCalculator.calc(record.getDueTime(), record.getReturnTime(), now);
        vo.setOverdue(calc.overdue());
        vo.setOverdueDays(calc.overdueDays());
        vo.setRemainingDays(calc.remainingDays());
        return vo;
    }

    private Map<Long, String> batchTitles(List<BorrowRecord> records) {
        Set<Long> ids = records.stream().map(BorrowRecord::getBookId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Collections.emptyMap();
        }
        return bookMapper.selectByIds(ids).stream()
                .collect(Collectors.toMap(Book::getId, Book::getTitle, (a, b) -> a));
    }

    private Map<Long, String> batchReaderNames(List<BorrowRecord> records) {
        Set<Long> ids = records.stream().map(BorrowRecord::getReaderId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Collections.emptyMap();
        }
        return readerMapper.selectByIds(ids).stream()
                .collect(Collectors.toMap(Reader::getId, Reader::getName, (a, b) -> a));
    }
}
