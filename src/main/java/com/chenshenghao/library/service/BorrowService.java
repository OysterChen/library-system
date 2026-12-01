package com.chenshenghao.library.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.chenshenghao.library.dto.BorrowDTO;
import com.chenshenghao.library.vo.BorrowRecordVO;
import com.chenshenghao.library.vo.RenewResultVO;
import com.chenshenghao.library.vo.ReturnResultVO;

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
     *
     * @return 归还结果，含是否逾期与逾期天数
     */
    ReturnResultVO returnBook(Long recordId);

    /**
     * 续借：借阅中且未逾期的记录，应还时间在原到期日基础上顺延一个借期。
     * 已逾期不允许续借，每笔最多续借 {@code MAX_RENEW_TIMES} 次。
     *
     * @return 续借结果，含新的应还时间
     */
    RenewResultVO renew(Long recordId);

    /**
     * 借阅记录分页，每条记录带书名、读者名和逾期信息
     *
     * @param overdueOnly true 时只返回当前逾期未归还的记录
     */
    IPage<BorrowRecordVO> pageRecords(long pageNum, long pageSize, Long readerId, Integer status,
                                      Boolean overdueOnly);

    /**
     * 当前逾期未归还的记录数
     */
    long countOverdue();

    /**
     * 校验某条借阅记录是否属于指定读者，不属于抛 403。
     * 读者角色的越权防护靠它。
     */
    void assertBelongsTo(Long recordId, Long readerId);
}
