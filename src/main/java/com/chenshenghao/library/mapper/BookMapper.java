package com.chenshenghao.library.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.chenshenghao.library.entity.Book;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

/**
 * Mapper 层：继承 BaseMapper 就有了单表 CRUD，不用写 XML。
 * 库存增减用自定义 SQL，把并发控制压到数据库一层。
 */
@Mapper
public interface BookMapper extends BaseMapper<Book> {

    /**
     * 扣库存。
     * WHERE 条件里带 available_stock > 0，是并发安全的写法：
     * 两个线程同时借最后一本，只有一个能 UPDATE 成功，另一个影响行数为 0。
     * 如果先 SELECT 再 UPDATE，就会出现"超借"。
     *
     * @return 影响行数，0 表示库存不足
     */
    @Update("UPDATE book SET available_stock = available_stock - 1 " +
            "WHERE id = #{bookId} AND available_stock > 0 AND deleted = 0")
    int deductStock(@Param("bookId") Long bookId);

    /**
     * 还书加库存，上限不超过馆藏总量
     *
     * @return 影响行数
     */
    @Update("UPDATE book SET available_stock = available_stock + 1 " +
            "WHERE id = #{bookId} AND available_stock < total_stock AND deleted = 0")
    int restoreStock(@Param("bookId") Long bookId);

    /**
     * 统计某 ISBN 的记录数，【包含已逻辑删除的】。
     * 原因同 ReaderMapper：唯一索引不管逻辑删除，已删除的 ISBN 仍占用索引。
     */
    @Select("SELECT COUNT(*) FROM book WHERE isbn = #{isbn}")
    long countByIsbnIgnoreLogicDelete(@Param("isbn") String isbn);
}
