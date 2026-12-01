package com.chenshenghao.library.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.chenshenghao.library.dto.BorrowDTO;
import com.chenshenghao.library.entity.BorrowRecord;

/**
 * 借还书业务
 */
public interface BorrowService {

    /**
     * 借书：校验读者、图书、库存、重复借阅，然后扣库存 + 写借阅记录（同一事务）
     *
     * @return 借阅记录 id
     */
    Long borrow(BorrowDTO dto);

    /**
     * 还书：校验记录状态，改状态 + 回补库存（同一事务）
     */
    void returnBook(Long recordId);

    /**
     * 借阅记录分页
     */
    IPage<BorrowRecord> pageRecords(long pageNum, long pageSize, Long readerId, Integer status);
}
