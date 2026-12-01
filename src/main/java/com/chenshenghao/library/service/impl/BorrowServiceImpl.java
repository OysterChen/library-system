package com.chenshenghao.library.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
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
import com.chenshenghao.library.service.BorrowService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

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
        BorrowRecord record = new BorrowRecord();
        record.setBookId(bookId);
        record.setReaderId(readerId);
        record.setBorrowTime(LocalDateTime.now());
        record.setDueTime(LocalDateTime.now().plusDays(BORROW_DAYS));
        record.setStatus(0);
        borrowRecordMapper.insert(record);

        log.info("借书成功 recordId={}, bookId={}, readerId={}", record.getId(), bookId, readerId);
        return record.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void returnBook(Long recordId) {
        BorrowRecord record = borrowRecordMapper.selectById(recordId);
        if (record == null) {
            throw new BusinessException(404, "借阅记录不存在：id=" + recordId);
        }
        if (record.getStatus() != null && record.getStatus() == 1) {
            throw new BusinessException("该记录已归还，请勿重复操作");
        }

        record.setStatus(1);
        record.setReturnTime(LocalDateTime.now());
        borrowRecordMapper.updateById(record);

        int affected = bookMapper.restoreStock(record.getBookId());
        if (affected == 0) {
            // 库存已经等于总量还加不上，说明数据异常，抛异常让事务回滚
            throw new BusinessException("库存回补失败，图书数据可能异常");
        }

        log.info("还书成功 recordId={}, bookId={}", recordId, record.getBookId());
    }

    @Override
    public IPage<BorrowRecord> pageRecords(long pageNum, long pageSize, Long readerId, Integer status) {
        Page<BorrowRecord> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<BorrowRecord> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(readerId != null, BorrowRecord::getReaderId, readerId)
                .eq(status != null, BorrowRecord::getStatus, status)
                .orderByDesc(BorrowRecord::getId);
        return borrowRecordMapper.selectPage(page, wrapper);
    }
}
