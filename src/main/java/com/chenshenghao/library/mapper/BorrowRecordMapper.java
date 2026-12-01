package com.chenshenghao.library.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chenshenghao.library.entity.BorrowRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

@Mapper
public interface BorrowRecordMapper extends BaseMapper<BorrowRecord> {

    /**
     * 续借：把应还时间往后延，续借次数 +1。
     *
     * 条件里带上 renew_count = #{expectedCount}，是把它当乐观锁用：
     * 两次点击同时到达时，只有一次能匹配上原值，另一次影响行数为 0 被拒绝，
     * 不会出现"续借次数被加了两次、期限被延了 60 天"。
     */
    @Update("UPDATE borrow_record SET due_time = #{newDue}, renew_count = renew_count + 1 " +
            "WHERE id = #{id} AND renew_count = #{expectedCount} AND status = 0")
    int renewOnce(@Param("id") Long id,
                  @Param("newDue") LocalDateTime newDue,
                  @Param("expectedCount") Integer expectedCount);
}
